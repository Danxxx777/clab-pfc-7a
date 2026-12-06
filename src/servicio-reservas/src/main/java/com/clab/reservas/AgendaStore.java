package com.clab.reservas;

import java.time.*;
import java.util.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Una única base local; la exclusión inicial es global y deliberadamente conservadora. */
public class AgendaStore {
    final JdbcTemplate db;
    final ObjectMapper mapper;
    final TransactionTemplate tx;
    public AgendaStore(JdbcTemplate db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
        tx = new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(db.getDataSource())));
        tx.setTimeout(15);
    }
    public void migrar() {
        db.execute("""
                CREATE TABLE IF NOT EXISTS clab_reserva (
                id VARCHAR(36) PRIMARY KEY, laboratorio_id BIGINT NOT NULL,
                usuario VARCHAR(100) NOT NULL, inicio VARCHAR(40) NOT NULL, fin VARCHAR(40) NOT NULL)
                """);
        db.execute("ALTER TABLE clab_reserva ADD COLUMN IF NOT EXISTS datos TEXT");
        db.execute("CREATE TABLE IF NOT EXISTS clab_agenda_lock (id INTEGER PRIMARY KEY)");
        if (db.queryForObject("SELECT COUNT(*) FROM clab_agenda_lock", Integer.class) == 0)
            db.update("INSERT INTO clab_agenda_lock VALUES (1)");
        db.execute("""
                CREATE TABLE IF NOT EXISTS clab_intento (
                usuario VARCHAR(100) NOT NULL, clave VARCHAR(128) NOT NULL,
                cuerpo TEXT NOT NULL, resultado TEXT NOT NULL, expira BIGINT NOT NULL,
                PRIMARY KEY (usuario, clave))
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS clab_auditoria_reserva (
                id VARCHAR(36) PRIMARY KEY, usuario VARCHAR(100) NOT NULL,
                reserva_id VARCHAR(36) NOT NULL REFERENCES clab_reserva(id), fecha VARCHAR(40) NOT NULL)
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS clab_cambio_reserva (
                id VARCHAR(36) PRIMARY KEY, auditoria_id VARCHAR(36) NOT NULL REFERENCES clab_auditoria_reserva(id),
                datos TEXT NOT NULL)
                """);
    }
    public record Resultado(Map<String, Object> reserva, boolean repetida) {}
    public Resultado crear(String user, String key, Map<String, Object> input, Runnable dependencies) {
        return Objects.requireNonNull(tx.execute(status -> {
            // Todas las instancias usan la misma fila en la base, no un synchronized del proceso.
            db.queryForObject("SELECT id FROM clab_agenda_lock WHERE id=1 FOR UPDATE", Integer.class);
            String canonical = json(new TreeMap<>(input));
            var previous = db.queryForList("SELECT cuerpo,resultado FROM clab_intento WHERE usuario=? AND clave=? AND expira>?",
                    user, key, Instant.now().getEpochSecond());
            if (!previous.isEmpty()) {
                if (!canonical.equals(previous.getFirst().get("cuerpo"))) throw new AgendaError(409, "CLAVE_REUTILIZADA");
                return new Resultado(parse((String) previous.getFirst().get("resultado")), true);
            }
            Instant start = fecha(input.get("inicio")), end = fecha(input.get("fin"));
            if (!start.isAfter(Instant.now()) || !end.isAfter(start)) throw new AgendaError(400, "SOLICITUD_INVALIDA");
            dependencies.run(); // Un fallo ocurre antes de cualquier INSERT de negocio o auditoría.
            long lab = ((Number) input.get("laboratorioId")).longValue();
            if (ocupado(lab, start, end)) throw new AgendaError(409, "CONFLICTO_NEGOCIO");
            var result = new LinkedHashMap<String, Object>(input);
            String id = UUID.randomUUID().toString();
            result.put("id", id);
            result.put("usuario", user);
            result.put("estado", "CONFIRMADA");
            result.put("motivoCancelacion", null);
            String payload = json(result);
            db.update("INSERT INTO clab_reserva (id,laboratorio_id,usuario,inicio,fin,datos) VALUES (?,?,?,?,?,?)",
                    id, lab, user, input.get("inicio"), input.get("fin"), payload);
            String audit = UUID.randomUUID().toString();
            db.update("INSERT INTO clab_auditoria_reserva VALUES (?,?,?,?)", audit, user, id, Instant.now().toString());
            db.update("INSERT INTO clab_cambio_reserva VALUES (?,?,?)", UUID.randomUUID().toString(), audit, payload);
            db.update("DELETE FROM clab_intento WHERE usuario=? AND clave=?", user, key);
            db.update("INSERT INTO clab_intento VALUES (?,?,?,?,?)",
                    user, key, canonical, payload, Instant.now().plusSeconds(86400).getEpochSecond());
            return new Resultado(result, false);
        }));
    }
    public boolean ocupado(long lab, Instant start, Instant end) {
        for (var row : db.queryForList("SELECT inicio,fin FROM clab_reserva WHERE laboratorio_id=?", lab)) {
            try {
                Instant a = fecha(row.get("inicio")), b = fecha(row.get("fin"));
                if (!b.isAfter(a)) throw new IllegalArgumentException();
                if (a.isBefore(end) && b.isAfter(start)) return true;
            } catch (IllegalArgumentException | DateTimeException error) {
                throw new AgendaError(409, "DATOS_LEGADOS_INCOMPLETOS");
            }
        }
        return false;
    }
    public Map<String, Object> intento(String user, String key) {
        var rows = db.queryForList("SELECT resultado FROM clab_intento WHERE usuario=? AND clave=? AND expira>?",
                user, key, Instant.now().getEpochSecond());
        if (rows.isEmpty()) throw new AgendaError(404, "RECURSO_NO_ENCONTRADO");
        return parse((String) rows.getFirst().get("resultado"));
    }
    public Map<String, Object> consultar(String user, String id) {
        var rows = db.queryForList("SELECT datos FROM clab_reserva WHERE id=? AND usuario=?", id, user);
        if (rows.isEmpty()) throw new AgendaError(404, "RECURSO_NO_ENCONTRADO");
        return parse((String) rows.getFirst().get("datos"));
    }
    public Map<String, Object> listar(String user, Long lab, int page, int size) {
        var args = new ArrayList<Object>();
        args.add(user);
        String condition = " WHERE usuario=?";
        if (lab != null) { condition += " AND laboratorio_id=?"; args.add(lab); }
        // Ordeno por instante, no por texto con offsets potencialmente diferentes.
        var all = db.queryForList("SELECT datos FROM clab_reserva" + condition, args.toArray()).stream()
                .map(row -> parse((String) row.get("datos")))
                .sorted(Comparator.<Map<String, Object>, Instant>comparing(r -> fecha(r.get("inicio")))
                        .thenComparing(r -> (String) r.get("id"))).toList();
        long offset = (long) page * size;
        var items = all.stream().skip(offset).limit(size).toList();
        return Map.of("items", items, "page", page, "size", size, "totalElements", all.size(),
                "totalPages", (all.size() + size - 1) / size);
    }
    static Instant fecha(Object value) { return OffsetDateTime.parse((String) value).toInstant(); }
    String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException(error); }
    }
    Map<String, Object> parse(String value) {
        if (value == null) throw new AgendaError(409, "DATOS_LEGADOS_INCOMPLETOS");
        try { return mapper.readValue(value, new TypeReference<>() {}); }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new AgendaError(409, "DATOS_LEGADOS_INCOMPLETOS"); }
    }
}
