package com.clab.identidad;

import java.util.*;
import java.security.SecureRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IdentidadTest {
    static final String PASSWORD = UUID.randomUUID().toString();
    static final String INTERNAL = UUID.randomUUID().toString();
    static final String SECRET;
    static {
        byte[] bytes = new byte[32]; new SecureRandom().nextBytes(bytes);
        SECRET = Base64.getEncoder().encodeToString(bytes);
    }
    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:identidad;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE");
        properties.add("spring.datasource.username", () -> "sa");
        properties.add("spring.datasource.password", () -> "");
        properties.add("CLAB_JWT_SECRET_BASE64", () -> SECRET);
        properties.add("CLAB_INTERNAL_KEY", () -> INTERNAL);
        properties.add("CLAB_BOOTSTRAP_USER", () -> "prueba");
        properties.add("CLAB_BOOTSTRAP_PASSWORD_HASH", () -> new BCryptPasswordEncoder().encode(PASSWORD));
    }
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @BeforeEach
    void limpiarRolesDePrueba() { db.update("DELETE FROM clab_usuario_rol WHERE usuario='prueba'"); }

    private String login() {
        return (String) http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba", "password", PASSWORD), Map.class).getBody().get("access_token");
    }
    private Map tokens() {
        var response = http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba", "password", PASSWORD), Map.class);
        assertEquals("no-store", response.getHeaders().getFirst("Cache-Control"));
        return response.getBody();
    }
    private ResponseEntity<Map> refresh(Object value) {
        return http.postForEntity("/api/v1/auth/renovaciones", Map.of("refresh_token", value), Map.class);
    }
    private ResponseEntity<Void> logout(Object token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth((String) token);
        return http.exchange("/api/v1/auth/sesion", HttpMethod.DELETE, new HttpEntity<>(headers), Void.class);
    }
    @Test
    void rotoRenovacionYRevocoAccessAnteriorSinGuardarTokenEnClaro() {
        var old = tokens();
        String opaque = (String) old.get("refresh_token");
        assertEquals(43, opaque.length());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM clab_renovacion WHERE hash=?", Integer.class, opaque));
        var response = refresh(opaque);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("no-store", response.getHeaders().getFirst("Cache-Control"));
        var next = response.getBody();
        assertNotEquals(opaque, next.get("refresh_token"));
        assertEquals(401, verificar((String) old.get("access_token")).getStatusCode().value());
        assertEquals(200, verificar((String) next.get("access_token")).getStatusCode().value());
        assertEquals(401, refresh(opaque).getStatusCode().value());
    }
    @Test
    void cierroSoloMiSesionYDeniegoSuRenovacion() {
        var first = tokens(); var other = tokens();
        assertEquals(204, logout(first.get("access_token")).getStatusCode().value());
        assertEquals(401, verificar((String) first.get("access_token")).getStatusCode().value());
        assertEquals(401, refresh(first.get("refresh_token")).getStatusCode().value());
        assertEquals(200, verificar((String) other.get("access_token")).getStatusCode().value());
        assertEquals(401, logout(first.get("access_token")).getStatusCode().value());
    }
    @Test
    void renuevoTrasExpirarAccessSinExtenderPlazoAbsoluto() {
        var old = tokens();
        String token = (String) old.get("access_token");
        db.update("UPDATE clab_sesion SET expira=0 WHERE usuario='prueba'");
        Long expiry = db.queryForObject("SELECT MAX(expira) FROM clab_renovacion", Long.class);
        assertEquals(401, verificar(token).getStatusCode().value());
        var next = refresh(old.get("refresh_token"));
        assertEquals(200, next.getStatusCode().value());
        assertEquals(expiry, db.queryForObject("SELECT MAX(expira) FROM clab_renovacion", Long.class));
        assertEquals(200, verificar((String) next.getBody().get("access_token")).getStatusCode().value());
    }
    @Test
    void rechazoRenovacionExpiradaOUsuarioInactivo() {
        var old = tokens();
        db.update("UPDATE clab_usuario SET activo=FALSE WHERE usuario='prueba'");
        try { assertEquals(401, refresh(old.get("refresh_token")).getStatusCode().value()); }
        finally { db.update("UPDATE clab_usuario SET activo=TRUE WHERE usuario='prueba'"); }
        db.update("UPDATE clab_renovacion SET expira=0");
        assertEquals(401, refresh(old.get("refresh_token")).getStatusCode().value());
    }
    @Test
    void rechazoRenovacionInvalidaSinSecretosEnErrores() {
        assertEquals(401, refresh("no-es-un-token-real").getStatusCode().value());
        for (Map<?, ?> body : List.of(Map.of(), Map.of("refresh_token", ""),
                Map.of("refresh_token", 123), Map.of("refresh_token", "x", "usuario", "otro"))) {
            var result = http.postForEntity("/api/v1/auth/renovaciones", body, Map.class);
            assertEquals(400, result.getStatusCode().value());
            assertEquals(Set.of("codigo"), result.getBody().keySet());
        }
    }
    @Test
    void dosRenovacionesConcurrentesProducenUnSoloSucesor() throws Exception {
        var old = tokens();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var latch = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Integer> action = () -> {
                latch.await(); return refresh(old.get("refresh_token")).getStatusCode().value();
            };
            var a = pool.submit(action); var b = pool.submit(action); latch.countDown();
            var statuses = new ArrayList<>(List.of(a.get(), b.get())); Collections.sort(statuses);
            assertEquals(List.of(200, 401), statuses);
        }
    }
    @Test
    void falloAlEmitirSucesorRevierteRotacionCompleta() {
        var old = tokens();
        var ids = db.queryForList("SELECT id FROM clab_sesion", String.class);
        String allowed = String.join(",", ids.stream().map(id -> "'" + id + "'").toList());
        db.execute("ALTER TABLE clab_sesion ADD CONSTRAINT fallo_sucesor CHECK (id IN (" + allowed + "))");
        try { assertEquals(503, refresh(old.get("refresh_token")).getStatusCode().value()); }
        finally { db.execute("ALTER TABLE clab_sesion DROP CONSTRAINT fallo_sucesor"); }
        assertEquals(200, verificar((String) old.get("access_token")).getStatusCode().value());
        assertEquals(200, refresh(old.get("refresh_token")).getStatusCode().value());
    }
    @Test
    void renovarUsaPermisosActualesSinRecuperarRolesRevocados() {
        db.update("INSERT INTO clab_usuario_rol VALUES ('prueba','DOCENTE')");
        var old = tokens();
        db.update("DELETE FROM clab_usuario_rol WHERE usuario='prueba'");
        var next = refresh(old.get("refresh_token")).getBody();
        assertEquals("diagnostico:leer", verificar((String) next.get("access_token")).getBody().get("scope"));
    }
    private ResponseEntity<Map> verificar(String token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.set("X-Clab-Internal-Key", INTERNAL);
        return http.postForEntity("/internal/auth/verificar", new HttpEntity<>(null, headers), Map.class);
    }
    @Test
    void validoReferenciasAcademicasRealesYRevocacionDeDocencia() {
        db.update("INSERT INTO clab_usuario_rol VALUES ('prueba','DOCENTE')");
        db.update("INSERT INTO clab_periodo VALUES (901,0,4102444800,TRUE)");
        db.update("INSERT INTO clab_asignatura VALUES (901,'Asignatura ficticia',TRUE)");
        db.update("INSERT INTO clab_docencia VALUES ('prueba',901,901)");
        try {
            var headers = new HttpHeaders();
            headers.setBearerAuth(login());
            headers.set("X-Clab-Internal-Key", INTERNAL);
            var input = Map.of("periodoId", 901, "asignaturaId", 901,
                    "inicio", "2027-01-01T10:00:00Z", "fin", "2027-01-01T11:00:00Z");
            var entity = new HttpEntity<>(input, headers);
            assertEquals(200, http.postForEntity("/internal/academico/validar-reserva", entity, Map.class).getStatusCode().value());
            headers.remove("X-Clab-Internal-Key");
            assertEquals(403, http.postForEntity("/internal/academico/validar-reserva",
                    new HttpEntity<>(input, headers), Map.class).getStatusCode().value());
            headers.set("X-Clab-Internal-Key", INTERNAL);
            db.update("UPDATE clab_periodo SET activo=FALSE WHERE id=901");
            assertEquals(409, http.postForEntity("/internal/academico/validar-reserva",
                    new HttpEntity<>(input, headers), Map.class).getStatusCode().value());
            db.update("UPDATE clab_periodo SET activo=TRUE WHERE id=901");
            db.update("DELETE FROM clab_docencia WHERE periodo_id=901");
            assertEquals(403, http.postForEntity("/internal/academico/validar-reserva",
                    new HttpEntity<>(input, headers), Map.class).getStatusCode().value());
        } finally {
            db.update("DELETE FROM clab_docencia WHERE periodo_id=901");
            db.update("DELETE FROM clab_asignatura WHERE id=901");
            db.update("DELETE FROM clab_periodo WHERE id=901");
        }
    }

    @Test
    void bootstrapNoRecibePermisosAdministrativos() {
        assertEquals("diagnostico:leer", verificar(login()).getBody().get("scope"));
    }

    @Test
    void revocarRolQuitaPermisosDeUnTokenTodaviaVigente() {
        db.update("INSERT INTO clab_usuario_rol VALUES ('prueba','ADMIN_SISTEMA')");
        String token = login();
        assertTrue(((String) verificar(token).getBody().get("scope")).contains("laboratorios:gestionar"));
        db.update("DELETE FROM clab_usuario_rol WHERE usuario='prueba'");
        assertEquals("diagnostico:leer", verificar(token).getBody().get("scope"));
    }

    @Test
    void concederRolNoAmpliaUnTokenEmitidoAntesDeLaConcesion() {
        String old = login();
        db.update("INSERT INTO clab_usuario_rol VALUES ('prueba','ADMIN_SISTEMA')");
        assertEquals("diagnostico:leer", verificar(old).getBody().get("scope"));
        assertTrue(((String) verificar(login()).getBody().get("scope")).contains("laboratorios:global"));
    }

    @Test
    void rechazaUsuarioDesactivadoAunqueSuSesionNoEsteRevocada() {
        String token = login();
        db.update("UPDATE clab_usuario SET activo=FALSE WHERE usuario='prueba'");
        try { assertEquals(401, verificar(token).getStatusCode().value()); }
        finally { db.update("UPDATE clab_usuario SET activo=TRUE WHERE usuario='prueba'"); }
    }

    @Test
    void emiteVerificaYRechazaSesionRevocada() {
        var response = http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba", "password", PASSWORD), Map.class);
        assertEquals(200, response.getStatusCode().value());
        String token = (String) response.getBody().get("access_token");
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.set("X-Clab-Internal-Key", INTERNAL);
        var request = new HttpEntity<>(null, headers);
        assertEquals(200, http.postForEntity("/internal/auth/verificar", request, Map.class).getStatusCode().value());
        db.update("UPDATE clab_sesion SET revocada=TRUE");
        assertEquals(401, http.postForEntity("/internal/auth/verificar", request, Map.class).getStatusCode().value());
    }

    @Test
    void rechazaPasswordIncorrectaYClaveInternaAusente() {
        assertEquals(401, http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba", "password", "incorrecta"), Map.class).getStatusCode().value());
        assertEquals(403, http.postForEntity("/internal/auth/verificar", Map.of(), Map.class).getStatusCode().value());
    }

    @Test
    void rechazaFirmaInvalidaYCompruebaBase() {
        var headers = new HttpHeaders();
        headers.setBearerAuth("no.es.jwt");
        headers.set("X-Clab-Internal-Key", INTERNAL);
        assertEquals(401, http.postForEntity("/internal/auth/verificar",
                new HttpEntity<>(null, headers), Map.class).getStatusCode().value());
        assertEquals(200, http.getForEntity("/health", Map.class).getStatusCode().value());
    }

    @Test
    void rechazaCredencialesIncompletas() {
        assertEquals(400, http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba"), Map.class).getStatusCode().value());
    }

    @Test
    void rechazaTokenFirmadoConAudienciaIncorrectaOExpirado() {
        var response = http.postForEntity("/api/v1/auth/token",
                Map.of("usuario", "prueba", "password", PASSWORD), Map.class);
        String valid = (String) response.getBody().get("access_token");
        String payload = new String(Base64.getUrlDecoder().decode(valid.split("\\.")[1]),
                java.nio.charset.StandardCharsets.UTF_8);
        try {
            var parsed = new com.fasterxml.jackson.databind.ObjectMapper().readTree(payload);
            String id = parsed.get("jti").asText();
            for (boolean expired : new boolean[]{false, true}) {
                var secret = new javax.crypto.spec.SecretKeySpec(Base64.getDecoder().decode(SECRET), "HmacSHA256");
                var encoder = new org.springframework.security.oauth2.jwt.NimbusJwtEncoder(
                        new com.nimbusds.jose.jwk.source.ImmutableSecret<>(secret));
                var now = java.time.Instant.now();
                var claims = org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                        .issuer("clab-identidad").subject("prueba").id(id)
                        .audience(List.of(expired ? "clab-api" : "otra-api"))
                        .issuedAt(now.minusSeconds(300)).expiresAt(expired ? now.minusSeconds(120) : now.plusSeconds(300))
                        .claim("scope", "diagnostico:leer").build();
                var header = org.springframework.security.oauth2.jwt.JwsHeader
                        .with(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build();
                String token = encoder.encode(org.springframework.security.oauth2.jwt.JwtEncoderParameters
                        .from(header, claims)).getTokenValue();
                var headers = new HttpHeaders();
                headers.setBearerAuth(token);
                headers.set("X-Clab-Internal-Key", INTERNAL);
                assertEquals(401, http.postForEntity("/internal/auth/verificar",
                        new HttpEntity<>(null, headers), Map.class).getStatusCode().value());
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new AssertionError(error);
        }
    }
}
