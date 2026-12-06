package com.clab.reservas;

import java.net.URI;
import java.time.*;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

@RestController
@Profile("e2")
public class AgendaController {
    private final AgendaStore store;
    private final RestClient labs;
    private final RestClient identity;
    private final String key;
    public AgendaController(AgendaStore store, Environment env) {
        this.store = store;
        labs = client(env.getProperty("LABORATORIOS_URL", "http://127.0.0.1:8081"));
        identity = client(env.getProperty("IDENTIDAD_URL", "http://127.0.0.1:8083"));
        key = env.getRequiredProperty("CLAB_INTERNAL_KEY");
    }
    static RestClient client(String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    @PostMapping("/api/v1/reservas")
    public ResponseEntity<Map<String, Object>> crear(@RequestBody Map<String, Object> input,
            @RequestHeader(value="Idempotency-Key", defaultValue="") String idempotency,
            HttpServletRequest request) {
        clave(idempotency);
        validar(input);
        var result = store.crear(user(request), idempotency, input, () -> {
            var response = identity.post().uri("/internal/academico/validar-reserva")
                    .header("Authorization", request.getHeader("Authorization"))
                    .header("X-Clab-Internal-Key", key).body(input).retrieve().body(Map.class);
            if (response == null || !Boolean.TRUE.equals(response.get("valido")))
                throw new AgendaError(503, "DEPENDENCIA_NO_DISPONIBLE");
            var lab = laboratorio(((Number) input.get("laboratorioId")).longValue(), request);
            if (!"ACTIVO".equals(lab.get("estado")) ||
                    ((Number) input.get("participantes")).longValue() > ((Number) lab.get("capacidad")).longValue())
                throw new AgendaError(409, "CONFLICTO_NEGOCIO");
        });
        return ResponseEntity.status(result.repetida() ? 200 : 201)
                .location(URI.create("/api/v1/reservas/" + result.reserva().get("id"))).body(result.reserva());
    }
    @GetMapping("/api/v1/reservas")
    public Map<String, Object> listar(HttpServletRequest request,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) Long laboratorioId) {
        if (page < 0 || size < 1 || size > 100 || (laboratorioId != null && laboratorioId < 1))
            throw new AgendaError(400, "SOLICITUD_INVALIDA");
        return store.listar(user(request), laboratorioId, page, size);
    }
    @GetMapping("/api/v1/reservas/solicitudes")
    public Map<String, Object> intento(@RequestParam String clave, HttpServletRequest request) {
        clave(clave);
        return store.intento(user(request), clave);
    }
    @GetMapping("/api/v1/reservas/{reservaId}")
    public Map<String, Object> consultar(@PathVariable String reservaId, HttpServletRequest request) {
        try { UUID.fromString(reservaId); }
        catch (IllegalArgumentException error) { throw new AgendaError(400, "SOLICITUD_INVALIDA"); }
        return store.consultar(user(request), reservaId);
    }
    @GetMapping("/api/v1/disponibilidades")
    public Map<String, Object> disponibilidad(@RequestParam long laboratorioId,
            @RequestParam String inicio, @RequestParam String fin, HttpServletRequest request) {
        Instant start = AgendaStore.fecha(inicio), end = AgendaStore.fecha(fin);
        if (laboratorioId < 1 || !end.isAfter(start)) throw new AgendaError(400, "SOLICITUD_INVALIDA");
        var lab = laboratorio(laboratorioId, request);
        var reasons = new ArrayList<String>();
        if (!"ACTIVO".equals(lab.get("estado"))) reasons.add("LABORATORIO_NO_OPERATIVO");
        if (store.ocupado(laboratorioId, start, end)) reasons.add("RESERVA");
        return Map.of("laboratorioId", laboratorioId, "inicio", inicio, "fin", fin,
                "disponible", reasons.isEmpty(), "motivos", reasons, "alternativas", List.of());
    }
    private Map<?, ?> laboratorio(long id, HttpServletRequest request) {
        var result = labs.get().uri("/api/v1/laboratorios/" + id)
                .header("Authorization", request.getHeader("Authorization")).retrieve().body(Map.class);
        if (result == null || !(result.get("capacidad") instanceof Number n) || n.longValue() < 1 ||
                !(result.get("estado") instanceof String state) || !Set.of("ACTIVO", "FUERA_DE_SERVICIO").contains(state))
            throw new AgendaError(503, "DEPENDENCIA_NO_DISPONIBLE");
        return result;
    }
    private static String user(HttpServletRequest request) { return (String) request.getAttribute("clab.usuario"); }
    static void clave(String value) {
        if (value.length() < 8 || value.length() > 128 || !value.matches("[A-Za-z0-9._:-]+"))
            throw new AgendaError(400, "SOLICITUD_INVALIDA");
    }
    static void validar(Map<String, Object> input) {
        if (!input.keySet().equals(Set.of("laboratorioId", "inicio", "fin", "actividad", "participantes", "periodoId", "asignaturaId")))
            throw new AgendaError(400, "SOLICITUD_INVALIDA");
        for (String field : List.of("laboratorioId", "participantes", "periodoId", "asignaturaId")) {
            Object value = input.get(field);
            if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 1)
                throw new AgendaError(400, "SOLICITUD_INVALIDA");
        }
        if (!(input.get("actividad") instanceof String activity) || activity.isBlank() || activity.length() > 1000 ||
                !(input.get("inicio") instanceof String) || !(input.get("fin") instanceof String))
            throw new AgendaError(400, "SOLICITUD_INVALIDA");
        Instant start = AgendaStore.fecha(input.get("inicio")), end = AgendaStore.fecha(input.get("fin"));
        if (!end.isAfter(start)) throw new AgendaError(400, "SOLICITUD_INVALIDA");
    }
}
