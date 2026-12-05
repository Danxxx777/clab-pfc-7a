package com.clab.laboratorios;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** SQL solo sobre el almacén de Laboratorios; auditoría y cambio en la misma transacción. */
public class CatalogoStore {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final TransactionTemplate transaction;

    public CatalogoStore(JdbcTemplate db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
        transaction = new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(db.getDataSource())));
    }

    public void migrar() {
        transaction.executeWithoutResult(status -> {
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_catalogo (
                        id BIGINT PRIMARY KEY, nombre VARCHAR(250) NOT NULL, activo BOOLEAN NOT NULL)
                    """);
            db.execute("ALTER TABLE clab_catalogo ALTER COLUMN nombre TYPE VARCHAR(250)");
            db.execute("ALTER TABLE clab_catalogo ADD COLUMN IF NOT EXISTS ubicacion VARCHAR(250)");
            db.execute("ALTER TABLE clab_catalogo ADD COLUMN IF NOT EXISTS capacidad BIGINT");
            db.execute("ALTER TABLE clab_catalogo ADD COLUMN IF NOT EXISTS equipamiento TEXT");
            db.execute("ALTER TABLE clab_catalogo ADD COLUMN IF NOT EXISTS revision BIGINT DEFAULT 0 NOT NULL");
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_acceso_laboratorio (
                        usuario VARCHAR(100) NOT NULL, laboratorio_id BIGINT NOT NULL REFERENCES clab_catalogo(id),
                        PRIMARY KEY (usuario, laboratorio_id))
                    """);
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_secuencia (
                        nombre VARCHAR(40) PRIMARY KEY, siguiente BIGINT NOT NULL)
                    """);
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_auditoria (
                        id VARCHAR(36) PRIMARY KEY, usuario VARCHAR(100) NOT NULL,
                        operacion VARCHAR(100) NOT NULL, recurso VARCHAR(100) NOT NULL,
                        fecha VARCHAR(40) NOT NULL)
                    """);
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_cambio (
                        id VARCHAR(36) PRIMARY KEY, secuencia BIGINT UNIQUE NOT NULL,
                        tipo VARCHAR(100) NOT NULL, recurso_id VARCHAR(100) NOT NULL,
                        revision BIGINT NOT NULL, fecha VARCHAR(40) NOT NULL,
                        auditoria_id VARCHAR(36) NOT NULL REFERENCES clab_auditoria(id), datos TEXT NOT NULL)
                    """);
            db.execute("""
                    CREATE TABLE IF NOT EXISTS clab_schema_version (
                        version INTEGER PRIMARY KEY, aplicada_en VARCHAR(40) NOT NULL)
                    """);
            if (db.queryForObject("SELECT COUNT(*) FROM clab_secuencia WHERE nombre='catalogo'", Integer.class) == 0) {
                Long next = db.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM clab_catalogo", Long.class);
                db.update("INSERT INTO clab_secuencia VALUES ('catalogo', ?)", next);
            }
            if (db.queryForObject("SELECT COUNT(*) FROM clab_secuencia WHERE nombre='cambio'", Integer.class) == 0)
                db.update("INSERT INTO clab_secuencia VALUES ('cambio', 1)");
            if (db.queryForObject("SELECT COUNT(*) FROM clab_schema_version WHERE version=1", Integer.class) == 0)
                db.update("INSERT INTO clab_schema_version VALUES (1, ?)", now());
        });
    }

    private long next(String sequence) {
        Long id = db.queryForObject("SELECT siguiente FROM clab_secuencia WHERE nombre=? FOR UPDATE", Long.class, sequence);
        db.update("UPDATE clab_secuencia SET siguiente=siguiente+1 WHERE nombre=?", sequence);
        return Objects.requireNonNull(id);
    }

    public Map<String, Object> listar(String user, boolean global, int page, int size) {
        return Objects.requireNonNull(transaction.execute(status -> {
            // SELECT con el mismo filtro en total y página; orden estable.
            String condition = global ? "" : " WHERE EXISTS (SELECT 1 FROM clab_acceso_laboratorio a " +
                    "WHERE a.laboratorio_id=c.id AND a.usuario=?)";
            Object[] countArgs = global ? new Object[]{} : new Object[]{user};
            Long total = db.queryForObject("SELECT COUNT(*) FROM clab_catalogo c" + condition, Long.class, countArgs);
            Object[] args = global ? new Object[]{size, (long) page * size} : new Object[]{user, size, (long) page * size};
            var items = db.query("SELECT c.* FROM clab_catalogo c" + condition + " ORDER BY c.id LIMIT ? OFFSET ?",
                    this::row, args).stream().map(this::publico).toList();
            return Map.of("items", items, "page", page, "size", size, "totalElements", total,
                    "totalPages", (total + size - 1) / size);
        }));
    }

    public Map<String, Object> consultar(long id, String user, boolean global) {
        comprobarAcceso(id, user, global);
        return publico(find(id, false));
    }

    public Map<String, Object> crear(Map<String, Object> input, String user, boolean global) {
        if (!global) throw new CatalogoError(403, "NO_AUTORIZADO");
        return Objects.requireNonNull(transaction.execute(status -> {
            long id = next("catalogo");
            db.update("INSERT INTO clab_catalogo (id,nombre,activo,ubicacion,capacidad,equipamiento,revision) VALUES (?,?,TRUE,?,?,?,1)",
                    id, input.get("nombre"), input.get("ubicacion"), input.get("capacidad"), json(input.get("equipamiento")));
            var result = publico(find(id, false));
            auditar(user, id, 1, result, "LABORATORIO_CREADO");
            return result;
        }));
    }

    public Map<String, Object> actualizar(long id, Map<String, Object> input, String user, boolean global) {
        comprobarAcceso(id, user, global);
        return Objects.requireNonNull(transaction.execute(status -> {
            var previous = find(id, true);
            var merged = new LinkedHashMap<>(previous);
            merged.putAll(input);
            // No relleno datos legados desconocidos con valores inventados.
            publico(merged);
            long revision = ((Number) previous.get("revision")).longValue() + 1;
            db.update("UPDATE clab_catalogo SET nombre=?,ubicacion=?,capacidad=?,equipamiento=?,revision=? WHERE id=?",
                    merged.get("nombre"), merged.get("ubicacion"), merged.get("capacidad"),
                    json(merged.get("equipamiento")), revision, id);
            var result = publico(find(id, false));
            auditar(user, id, revision, result, "LABORATORIO_ACTUALIZADO");
            return result;
        }));
    }

    private void comprobarAcceso(long id, String user, boolean global) {
        if (!global && db.queryForObject("SELECT COUNT(*) FROM clab_acceso_laboratorio WHERE usuario=? AND laboratorio_id=?",
                Integer.class, user, id) == 0) throw new CatalogoError(403, "NO_AUTORIZADO");
    }

    private Map<String, Object> find(long id, boolean lock) {
        var rows = db.query("SELECT * FROM clab_catalogo WHERE id=?" + (lock ? " FOR UPDATE" : ""), this::row, id);
        if (rows.isEmpty()) throw new CatalogoError(404, "RECURSO_NO_ENCONTRADO");
        return rows.getFirst();
    }

    private Map<String, Object> row(ResultSet result, int index) throws SQLException {
        var row = new LinkedHashMap<String, Object>();
        row.put("id", result.getLong("id"));
        row.put("nombre", result.getString("nombre"));
        row.put("ubicacion", result.getString("ubicacion"));
        row.put("capacidad", result.getObject("capacidad"));
        String equipment = result.getString("equipamiento");
        try {
            row.put("equipamiento", equipment == null ? null :
                    mapper.readValue(equipment, new TypeReference<List<String>>() {}));
        } catch (JsonProcessingException error) {
            throw new CatalogoError(409, "DATOS_LEGADOS_INCOMPLETOS");
        }
        row.put("estado", result.getBoolean("activo") ? "ACTIVO" : "FUERA_DE_SERVICIO");
        row.put("revision", result.getLong("revision"));
        return row;
    }

    private Map<String, Object> publico(Map<String, Object> row) {
        if (row.get("ubicacion") == null || row.get("capacidad") == null || row.get("equipamiento") == null)
            throw new CatalogoError(409, "DATOS_LEGADOS_INCOMPLETOS");
        var result = new LinkedHashMap<>(row);
        result.remove("revision");
        return result;
    }

    private void auditar(String user, long id, long revision, Map<String, Object> resource, String operation) {
        String auditId = UUID.randomUUID().toString();
        String date = now();
        db.update("INSERT INTO clab_auditoria VALUES (?,?,?,?,?)",
                auditId, user, operation, Long.toString(id), date);
        db.update("INSERT INTO clab_cambio VALUES (?,?,'LABORATORIO_ACTUALIZADO',?,?,?,?,?)",
                UUID.randomUUID().toString(), next("cambio"), Long.toString(id), revision, date, auditId, json(resource));
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException error) { throw new CatalogoError(500, "ERROR_INTERNO"); }
    }

    private static String now() { return OffsetDateTime.now(ZoneOffset.UTC).toString(); }
}
