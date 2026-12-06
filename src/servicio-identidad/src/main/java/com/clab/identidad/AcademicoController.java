package com.clab.identidad;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Validación interna real; el catálogo se aprovisiona explícitamente, no desde datos ficticios. */
@RestController
public class AcademicoController {
    private final IdentidadApplication identity;
    private final JdbcTemplate db;
    public AcademicoController(IdentidadApplication identity, JdbcTemplate db) {
        this.identity = identity;
        this.db = db;
    }
    @PostMapping("/internal/academico/validar-reserva")
    public Map<String, Boolean> validar(
            @RequestHeader(value="Authorization", defaultValue="") String token,
            @RequestHeader(value="X-Clab-Internal-Key", defaultValue="") String key,
            @RequestBody Map<String, Object> input) {
        var session = identity.verificar(key, token);
        if (!Arrays.asList(((String) session.get("scope")).split("\\s+")).contains("reservas:crear"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        try {
            long periodo = positive(input.get("periodoId")), asignatura = positive(input.get("asignaturaId"));
            if (!(input.get("inicio") instanceof String) || !(input.get("fin") instanceof String))
                throw new IllegalArgumentException();
            Instant start = OffsetDateTime.parse((String) input.get("inicio")).toInstant();
            Instant end = OffsetDateTime.parse((String) input.get("fin")).toInstant();
            if (!end.isAfter(start)) throw new IllegalArgumentException();
            var periods = db.queryForList("SELECT inicio,fin,activo FROM clab_periodo WHERE id=?", periodo);
            if (periods.isEmpty() || !Boolean.TRUE.equals(periods.getFirst().get("activo")) ||
                    start.isBefore(Instant.ofEpochSecond(((Number) periods.getFirst().get("inicio")).longValue())) ||
                    end.isAfter(Instant.ofEpochSecond(((Number) periods.getFirst().get("fin")).longValue())))
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            Integer grants = db.queryForObject("""
                    SELECT COUNT(*) FROM clab_docencia d JOIN clab_asignatura a ON a.id=d.asignatura_id
                    WHERE d.usuario=? AND d.periodo_id=? AND d.asignatura_id=? AND a.activo=TRUE
                    """, Integer.class, session.get("usuario"), periodo, asignatura);
            if (grants == null || grants != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            return Map.of("valido", true);
        } catch (IllegalArgumentException | DateTimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
    private static long positive(Object value) {
        if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 1)
            throw new IllegalArgumentException();
        return ((Number) value).longValue();
    }
}
