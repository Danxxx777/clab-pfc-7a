package com.clab.laboratorios;

import java.net.URI;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("e2")
@RequestMapping("/api/v1/laboratorios")
public class CatalogoController {
    private final CatalogoStore store;
    public CatalogoController(CatalogoStore store) { this.store = store; }

    @GetMapping
    public Map<String, Object> listar(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, HttpServletRequest request) {
        if (page < 0 || size < 1 || size > 100) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
        return store.listar(user(request), global(request), page, size);
    }

    @GetMapping("/{laboratorioId}")
    public Map<String, Object> consultar(@PathVariable long laboratorioId, HttpServletRequest request) {
        id(laboratorioId);
        return store.consultar(laboratorioId, user(request), global(request));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> crear(@RequestBody JsonNode body, HttpServletRequest request) {
        var result = store.crear(input(body, true), user(request), global(request));
        return ResponseEntity.created(URI.create("/api/v1/laboratorios/" + result.get("id"))).body(result);
    }

    @PatchMapping("/{laboratorioId}")
    public Map<String, Object> actualizar(@PathVariable long laboratorioId, @RequestBody JsonNode body,
            HttpServletRequest request) {
        id(laboratorioId);
        return store.actualizar(laboratorioId, input(body, false), user(request), global(request));
    }

    private static void id(long id) {
        if (id < 1) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
    }
    private static String user(HttpServletRequest request) {
        Object value = request.getAttribute("clab.usuario");
        if (!(value instanceof String user) || user.isBlank()) throw new CatalogoError(401, "NO_AUTENTICADO");
        return user;
    }
    private static boolean global(HttpServletRequest request) {
        return request.getAttribute("clab.permisos") instanceof Set<?> permissions &&
                permissions.contains("laboratorios:global");
    }

    private static Map<String, Object> input(JsonNode body, boolean complete) {
        Set<String> allowed = Set.of("nombre", "ubicacion", "capacidad", "equipamiento");
        if (!body.isObject() || body.isEmpty()) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
        var input = new LinkedHashMap<String, Object>();
        var keys = body.fieldNames();
        while (keys.hasNext()) if (!allowed.contains(keys.next())) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
        for (String field : allowed) {
            JsonNode value = body.get(field);
            if (value == null) {
                if (complete) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
                continue;
            }
            if (field.equals("capacidad")) {
                if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 1)
                    throw new CatalogoError(400, "SOLICITUD_INVALIDA");
                input.put(field, value.longValue());
            } else if (field.equals("equipamiento")) {
                if (!value.isArray()) throw new CatalogoError(400, "SOLICITUD_INVALIDA");
                var items = new ArrayList<String>();
                for (JsonNode item : value) items.add(validText(item));
                input.put(field, items);
            } else input.put(field, validText(value));
        }
        return input;
    }
    private static String validText(JsonNode value) {
        if (!value.isTextual() || value.textValue().isBlank() || value.textValue().length() > 250)
            throw new CatalogoError(400, "SOLICITUD_INVALIDA");
        return value.textValue();
    }
}
