package com.clab.laboratorios;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("e2")
class CatalogoTest {
    static final String KEY = UUID.randomUUID().toString();
    static final HttpServer IDENTITY;
    static {
        try {
            IDENTITY = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            IDENTITY.createContext("/internal/auth/verificar", exchange -> {
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                String user = "Bearer admin".equals(auth) ? "admin" : "tecnico";
                String scope = "Bearer admin".equals(auth)
                        ? "diagnostico:leer laboratorios:leer laboratorios:gestionar laboratorios:global"
                        : "Bearer tecnico".equals(auth) ? "diagnostico:leer laboratorios:leer laboratorios:gestionar"
                        : "diagnostico:leer";
                String body = "{\"usuario\":\"" + user + "\",\"scope\":\"" + scope + "\"}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            IDENTITY.start();
        } catch (java.io.IOException error) { throw new ExceptionInInitializerError(error); }
    }
    @AfterAll static void stop() { IDENTITY.stop(0); }
    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry properties) {
        properties.add("LABORATORIOS_DB_URL",
                () -> "jdbc:h2:mem:catalogo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        properties.add("LABORATORIOS_DB_USER", () -> "sa");
        properties.add("LABORATORIOS_DB_PASSWORD", () -> "");
        properties.add("CLAB_INTERNAL_KEY", () -> KEY);
        properties.add("IDENTIDAD_URL", () -> "http://127.0.0.1:" + IDENTITY.getAddress().getPort());
    }
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @Autowired CatalogoStore store;

    @BeforeEach void cleanFixture() {
        db.update("DELETE FROM clab_cambio");
        db.update("DELETE FROM clab_auditoria");
        db.update("DELETE FROM clab_acceso_laboratorio");
        db.update("DELETE FROM clab_catalogo");
        db.update("UPDATE clab_secuencia SET siguiente=1");
    }

    static Map<String, Object> input() {
        return Map.of("nombre", "Laboratorio ficticio", "ubicacion", "Ubicación de prueba",
                "capacidad", 30, "equipamiento", List.of("Computadores de prueba"));
    }
    HttpEntity<?> body(Object body, String token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }
    ResponseEntity<Map> call(String path, HttpMethod method, Object value, String token) {
        return http.exchange(path, method, body(value, token), Map.class);
    }
    long create() {
        var response = call("/api/v1/laboratorios", HttpMethod.POST, input(), "admin");
        assertEquals(201, response.getStatusCode().value());
        return ((Number) response.getBody().get("id")).longValue();
    }

    @Test void creaConsultaYAudita() {
        var response = call("/api/v1/laboratorios", HttpMethod.POST, input(), "admin");
        assertEquals(201, response.getStatusCode().value());
        long id = ((Number) response.getBody().get("id")).longValue();
        assertEquals("/api/v1/laboratorios/" + id, response.getHeaders().getFirst("Location"));
        var read = call("/api/v1/laboratorios/" + id, HttpMethod.GET, null, "admin");
        assertEquals("ACTIVO", read.getBody().get("estado"));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM clab_auditoria", Integer.class));
        assertEquals("LABORATORIO_CREADO", db.queryForObject("SELECT operacion FROM clab_auditoria", String.class));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
    }

    @Test void actualizaConPatchSinBorrarOtrosDatos() {
        long id = create();
        var response = call("/api/v1/laboratorios/" + id, HttpMethod.PATCH, Map.of("capacidad", 25), "admin");
        assertEquals(200, response.getStatusCode().value());
        assertEquals(25, response.getBody().get("capacidad"));
        assertEquals(input().get("nombre"), response.getBody().get("nombre"));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
    }

    @Test void rechazaSinTokenYSinPermiso() {
        assertEquals(401, http.getForEntity("/api/v1/laboratorios", Map.class).getStatusCode().value());
        assertEquals(403, call("/api/v1/laboratorios", HttpMethod.POST, input(), "diagnostico").getStatusCode().value());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM clab_catalogo", Integer.class));
    }

    @Test void restringeAlLaboratorioAsignado() {
        long id = create();
        var empty = call("/api/v1/laboratorios", HttpMethod.GET, null, "tecnico");
        assertEquals(List.of(), empty.getBody().get("items"));
        assertEquals(403, call("/api/v1/laboratorios/" + id, HttpMethod.GET, null, "tecnico").getStatusCode().value());
        db.update("INSERT INTO clab_acceso_laboratorio VALUES ('tecnico', ?)", id);
        assertEquals(200, call("/api/v1/laboratorios/" + id, HttpMethod.PATCH,
                Map.of("capacidad", 20), "tecnico").getStatusCode().value());
        assertEquals(403, call("/api/v1/laboratorios", HttpMethod.POST, input(), "tecnico").getStatusCode().value());
        db.update("DELETE FROM clab_acceso_laboratorio WHERE usuario='tecnico'");
        assertEquals(403, call("/api/v1/laboratorios/" + id, HttpMethod.GET, null, "tecnico").getStatusCode().value());
    }

    @Test void validaPaginacionYRecursoAusente() {
        create();
        var page = call("/api/v1/laboratorios?page=1&size=1", HttpMethod.GET, null, "admin");
        assertEquals(200, page.getStatusCode().value());
        assertEquals(List.of(), page.getBody().get("items"));
        assertEquals(1, page.getBody().get("totalElements"));
        assertEquals(400, call("/api/v1/laboratorios?page=-1", HttpMethod.GET, null, "admin").getStatusCode().value());
        assertEquals(400, call("/api/v1/laboratorios?size=101", HttpMethod.GET, null, "admin").getStatusCode().value());
        assertEquals(404, call("/api/v1/laboratorios/999", HttpMethod.GET, null, "admin").getStatusCode().value());
    }

    @Test void rechazaPropietarioEstadoYCapacidadInvalidos() {
        long id = create();
        assertEquals(400, call("/api/v1/laboratorios/" + id, HttpMethod.PATCH,
                Map.of("estado", "FUERA_DE_SERVICIO"), "admin").getStatusCode().value());
        assertEquals(400, call("/api/v1/laboratorios/" + id, HttpMethod.PATCH,
                Map.of("usuario", "suplantado"), "admin").getStatusCode().value());
        assertEquals(400, call("/api/v1/laboratorios/" + id, HttpMethod.PATCH,
                Map.of("capacidad", 0), "admin").getStatusCode().value());
        assertEquals(400, call("/api/v1/laboratorios/" + id, HttpMethod.PATCH,
                Map.of("nombre", "   "), "admin").getStatusCode().value());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
    }

    @Test void revierteCatalogoYAuditoriaSiFallaElCambioDurable() {
        db.execute("ALTER TABLE clab_cambio ADD CONSTRAINT fallo_prueba CHECK(tipo <> 'LABORATORIO_ACTUALIZADO')");
        try {
            assertEquals(503, call("/api/v1/laboratorios", HttpMethod.POST, input(), "admin").getStatusCode().value());
            assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM clab_catalogo", Integer.class));
            assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM clab_auditoria", Integer.class));
            assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
        } finally { db.execute("ALTER TABLE clab_cambio DROP CONSTRAINT fallo_prueba"); }
    }

    @Test void migraDatosLegadosSinInventarCapacidadYRepiteSinBorrar() {
        var legacy = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:legado-" + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", ""));
        legacy.execute("CREATE TABLE clab_catalogo (id BIGINT PRIMARY KEY,nombre VARCHAR(120),activo BOOLEAN)");
        legacy.update("INSERT INTO clab_catalogo VALUES (7,'Nombre legado',FALSE)");
        var migrated = new CatalogoStore(legacy, new ObjectMapper());
        migrated.migrar();
        migrated.migrar();
        assertNull(legacy.queryForObject("SELECT capacidad FROM clab_catalogo WHERE id=7", Long.class));
        assertEquals("Nombre legado", legacy.queryForObject("SELECT nombre FROM clab_catalogo WHERE id=7", String.class));
        assertEquals(409, assertThrows(CatalogoError.class, () -> migrated.consultar(7, "admin", true)).status());
        var corrected = migrated.actualizar(7, new HashMap<>(input()), "admin", true);
        assertEquals("FUERA_DE_SERVICIO", corrected.get("estado"));
        migrated.migrar();
        assertEquals(1, legacy.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
        assertEquals(1, legacy.queryForObject("SELECT COUNT(*) FROM clab_schema_version", Integer.class));
    }

    @Test void asignaIdsDistintosEnCreacionesConcurrentes() throws Exception {
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            var tasks = new ArrayList<java.util.concurrent.Callable<Long>>();
            for (int i = 0; i < 8; i++)
                tasks.add(() -> ((Number) store.crear(new HashMap<>(input()), "admin", true).get("id")).longValue());
            Set<Long> ids = new HashSet<>();
            for (var future : pool.invokeAll(tasks)) ids.add(future.get());
            assertEquals(8, ids.size());
            assertEquals(8, db.queryForObject("SELECT COUNT(*) FROM clab_cambio", Integer.class));
        }
    }
}
