package com.clab.gateway;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

@SpringBootApplication
@RestController
public class GatewayApplication {
    private final RestClient identidad;
    private final RestClient laboratorios;
    private final RestClient reservas;
    private final String internalKey;
    private final String laboratoriosUrl;
    private final String reservasUrl;

    public GatewayApplication(Environment env) {
        identidad = client(env.getProperty("IDENTIDAD_URL", "http://127.0.0.1:8083"));
        laboratoriosUrl = env.getProperty("LABORATORIOS_URL", "http://127.0.0.1:8081").replaceAll("/+$", "");
        reservasUrl = env.getProperty("RESERVAS_URL", "http://127.0.0.1:8082").replaceAll("/+$", "");
        laboratorios = client(laboratoriosUrl);
        reservas = client(reservasUrl);
        internalKey = env.getRequiredProperty("CLAB_INTERNAL_KEY");
        if (internalKey.length() < 32) throw new IllegalArgumentException("La clave interna requiere 32 caracteres");
    }

    static RestClient client(String url) {
        var factory = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public static void main(String[] args) { SpringApplication.run(GatewayApplication.class, args); }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("estado", "UP"); }

    @PostMapping({"/api/v1/auth/token", "/api/v1/auth/renovaciones"})
    public ResponseEntity<String> token(@RequestBody Map<String, Object> credentials,
            jakarta.servlet.http.HttpServletRequest request) {
        var response = identidad.post().uri(request.getRequestURI()).body(credentials).retrieve().toEntity(String.class);
        return ResponseEntity.status(response.getStatusCode()).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(response.getBody());
    }
    @DeleteMapping("/api/v1/auth/sesion")
    public ResponseEntity<Void> cerrar(@RequestHeader(value="Authorization", defaultValue="") String authorization) {
        if (!authorization.startsWith("Bearer ") || authorization.length() <= 7)
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        identidad.delete().uri("/api/v1/auth/sesion").header("Authorization", authorization)
                .retrieve().toBodilessEntity();
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    @GetMapping({"/api/v1/laboratorios/info", "/api/v1/reservas/comunicacion"})
    public ResponseEntity<String> protectedRoute(jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value="Authorization", defaultValue="") String authorization) {
        int status = authorize(authorization, "diagnostico:leer");
        if (status != 0) return error(status, status == 401 ? "NO_AUTENTICADO" : "NO_AUTORIZADO");
        boolean labs = request.getRequestURI().equals("/api/v1/laboratorios/info");
        return (labs ? laboratorios : reservas).get()
                .uri(labs ? "/api/laboratorios/info" : "/api/reservas/comunicacion")
                .header("Authorization", authorization).retrieve().toEntity(String.class);
    }

    @GetMapping({"/api/v1/laboratorios", "/api/v1/laboratorios/{laboratorioId}",
            "/api/v1/reservas", "/api/v1/reservas/{reservaId}", "/api/v1/reservas/solicitudes",
            "/api/v1/disponibilidades"})
    public ResponseEntity<String> catalogo(jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value="Authorization", defaultValue="") String authorization) {
        return forward(HttpMethod.GET, request, authorization, null);
    }

    @PostMapping({"/api/v1/laboratorios", "/api/v1/reservas"})
    public ResponseEntity<String> crearLaboratorio(jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value="Authorization", defaultValue="") String authorization,
            @RequestBody String body) {
        return forward(HttpMethod.POST, request, authorization, body);
    }

    @PatchMapping("/api/v1/laboratorios/{laboratorioId}")
    public ResponseEntity<String> actualizarLaboratorio(jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value="Authorization", defaultValue="") String authorization,
            @RequestBody String body) {
        return forward(HttpMethod.PATCH, request, authorization, body);
    }

    private ResponseEntity<String> forward(HttpMethod method, jakarta.servlet.http.HttpServletRequest request,
            String authorization, String body) {
        boolean agenda = !request.getRequestURI().startsWith("/api/v1/laboratorios");
        String permission = agenda ? (method == HttpMethod.GET ? "reservas:leer" : "reservas:crear") :
                (method == HttpMethod.GET ? "laboratorios:leer" : "laboratorios:gestionar");
        int status = authorize(authorization, permission);
        if (status != 0) return error(status, status == 401 ? "NO_AUTENTICADO" : "NO_AUTORIZADO");
        String uri = request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        // La query ya viene escapada; no vuelvo a codificar %2B de las zonas horarias.
        var outgoing = (agenda ? reservas : laboratorios).method(method)
                .uri(java.net.URI.create((agenda ? reservasUrl : laboratoriosUrl) + uri))
                .header("Authorization", authorization);
        if (agenda && request.getHeader("Idempotency-Key") != null)
            outgoing.header("Idempotency-Key", request.getHeader("Idempotency-Key"));
        if (body != null) outgoing.contentType(MediaType.APPLICATION_JSON).body(body);
        return outgoing.retrieve().toEntity(String.class);
    }

    private int authorize(String authorization, String permission) {
        if (!authorization.startsWith("Bearer ") || authorization.length() <= 7)
            return 401;
        Map<?, ?> identity = identidad.post().uri("/internal/auth/verificar")
                .header("X-Clab-Internal-Key", internalKey).header("Authorization", authorization)
                .retrieve().body(Map.class);
        return identity != null && identity.get("scope") instanceof String scope &&
                java.util.Arrays.asList(scope.split("\\s+")).contains(permission) ? 0 : 403;
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<String> remoteError(RestClientResponseException exception) {
        int status = exception.getStatusCode().value();
        if (status == 401) return error(401, "NO_AUTENTICADO");
        if (status == 403) return error(403, "NO_AUTORIZADO");
        if (status == 400) return error(400, "SOLICITUD_INVALIDA");
        if (status == 404) return error(404, "RECURSO_NO_ENCONTRADO");
        if (status == 409) {
            String code = "CONFLICTO_NEGOCIO";
            try {
                var body = new com.fasterxml.jackson.databind.ObjectMapper().readTree(exception.getResponseBodyAsString());
                if (body != null && java.util.Set.of("DATOS_LEGADOS_INCOMPLETOS", "CLAVE_REUTILIZADA")
                        .contains(body.path("codigo").asText()))
                    code = body.path("codigo").asText();
            } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) { }
            return ResponseEntity.status(409).contentType(MediaType.APPLICATION_JSON)
                    .body("{\"codigo\":\"" + code + "\",\"alternativas\":[]}");
        }
        if (status == 500) return error(500, "ERROR_INTERNO");
        return error(503, "DEPENDENCIA_NO_DISPONIBLE");
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<String> unavailable() { return error(503, "DEPENDENCIA_NO_DISPONIBLE"); }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<String> rejected(org.springframework.web.server.ResponseStatusException exception) {
        return error(exception.getStatusCode().value(), "NO_AUTENTICADO");
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<String> invalid() { return error(400, "SOLICITUD_INVALIDA"); }

    static ResponseEntity<String> error(int status, String code) {
        var result = ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (status == 401) result.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return result.body("{\"codigo\":\"" + code + "\"}");
    }
}
