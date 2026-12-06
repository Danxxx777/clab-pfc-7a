package com.clab.reservas;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class AgendaTest {
    JdbcTemplate db;
    AgendaStore store;
    Map<String, Object> input;
    @BeforeEach
    void setup() {
        db = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", ""));
        store = new AgendaStore(db, new ObjectMapper());
        store.migrar();
        input = new LinkedHashMap<>(Map.of("laboratorioId", 1, "inicio", Instant.now().plusSeconds(3600).toString(),
                "fin", Instant.now().plusSeconds(7200).toString(), "actividad", "Práctica", "participantes", 10,
                "periodoId", 1, "asignaturaId", 1));
    }
    AgendaStore.Resultado create(String key) { return store.crear("docente", key, input, () -> {}); }
    int count(String table) { return db.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }
    @Test void persistoYReproduzcoSinOtraConsultaRemota() {
        var original = create("intento-001");
        var repeated = store.crear("docente", "intento-001", input, () -> fail("No debo llamar dependencias"));
        assertFalse(original.repetida()); assertTrue(repeated.repetida());
        assertEquals(original.reserva(), repeated.reserva());
        assertEquals(original.reserva(), store.intento("docente", "intento-001"));
        for (String table : List.of("clab_reserva", "clab_intento", "clab_auditoria_reserva", "clab_cambio_reserva"))
            assertEquals(1, count(table));
    }
    @Test void cambioDeCuerpoConMismaClaveDa409() {
        create("intento-001"); input.put("actividad", "Otra");
        assertEquals(409, assertThrows(AgendaError.class, () -> create("intento-001")).status);
        assertEquals(1, count("clab_reserva"));
    }
    @Test void caidaRemotaNoEscribeNada() {
        assertThrows(AgendaError.class, () -> store.crear("docente", "intento-001", input,
                () -> { throw new AgendaError(503, "DEPENDENCIA_NO_DISPONIBLE"); }));
        for (String table : List.of("clab_reserva", "clab_intento", "clab_auditoria_reserva", "clab_cambio_reserva"))
            assertEquals(0, count(table));
    }
    @Test void falloDeCambioRevierteReservaAuditoriaEIntento() {
        db.execute("ALTER TABLE clab_cambio_reserva ADD CONSTRAINT fallo CHECK (datos='imposible')");
        assertThrows(org.springframework.dao.DataAccessException.class, () -> create("intento-001"));
        for (String table : List.of("clab_reserva", "clab_intento", "clab_auditoria_reserva", "clab_cambio_reserva"))
            assertEquals(0, count(table));
    }
    @Test void solapamientoYContiguidadEnUtc() {
        create("intento-001");
        assertEquals(409, assertThrows(AgendaError.class, () -> create("intento-002")).status);
        input.put("inicio", input.get("fin"));
        input.put("fin", Instant.now().plusSeconds(10800).toString());
        assertFalse(create("intento-003").repetida());
        assertEquals(2, count("clab_reserva"));
    }
    @Test void soloVeoMisReservas() {
        var original = create("intento-001");
        assertEquals(404, assertThrows(AgendaError.class,
                () -> store.consultar("otro", (String) original.reserva().get("id"))).status);
        assertEquals(0, store.listar("otro", null, 0, 20).get("totalElements"));
        assertEquals(404, assertThrows(AgendaError.class, () -> store.intento("otro", "intento-001")).status);
    }
    @Test void conservoLegadoYSuOcupacionSinInventarCampos() {
        db.update("INSERT INTO clab_reserva (id,laboratorio_id,usuario,inicio,fin) VALUES ('legado',1,'docente',?,?)",
                input.get("inicio"), input.get("fin"));
        store.migrar();
        assertEquals(1, count("clab_reserva"));
        assertEquals(409, assertThrows(AgendaError.class, () -> store.consultar("docente", "legado")).status);
        assertEquals(409, assertThrows(AgendaError.class, () -> create("intento-001")).status);
    }
    @Test void rechazaCuerpoInyectadoYDecimales() {
        input.put("usuario", "otro");
        assertThrows(AgendaError.class, () -> AgendaController.validar(input));
        input.remove("usuario"); input.put("participantes", 1.5);
        assertThrows(AgendaError.class, () -> AgendaController.validar(input));
    }
    @Test void noConfirmaFechasPasadas() {
        input.put("inicio", "2020-01-01T00:00:00Z");
        assertEquals(400, assertThrows(AgendaError.class, () -> create("intento-001")).status);
    }
    @Test void recreoStoreYConservoResultados() {
        var original = create("intento-001");
        store = new AgendaStore(db, new ObjectMapper()); store.migrar();
        assertEquals(original.reserva(), store.intento("docente", "intento-001"));
    }
    @Test void dosInstanciasConcurrentesNoDuplicanReserva() throws Exception {
        var other = new AgendaStore(db, new ObjectMapper());
        try (var pool = Executors.newFixedThreadPool(2)) {
            var gate = new CountDownLatch(1);
            Callable<Boolean> a = () -> {
                gate.await();
                try { create("intento-001"); return true; } catch (AgendaError error) { assertEquals(409, error.status); return false; }
            };
            Callable<Boolean> b = () -> {
                gate.await();
                try { other.crear("docente", "intento-002", input, () -> {}); return true; }
                catch (AgendaError error) { assertEquals(409, error.status); return false; }
            };
            var first = pool.submit(a); var second = pool.submit(b); gate.countDown();
            assertNotEquals(first.get(), second.get());
            assertEquals(1, count("clab_reserva"));
        }
    }
    @Test void expiraResultadoTras24HorasSinBorrarReserva() {
        create("intento-001");
        db.update("UPDATE clab_intento SET expira=0");
        assertEquals(404, assertThrows(AgendaError.class, () -> store.intento("docente", "intento-001")).status);
        assertEquals(1, count("clab_reserva"));
    }
}
