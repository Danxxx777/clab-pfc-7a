package com.clab.gateway;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

@SpringBootApplication
@RestController
public class GatewayApplication {
    private final RestClient identidad;
    private final RestClient laboratorios;
    private final RestClient reservas;
    private final String internalKey;

    public GatewayApplication(Environment env) {
        identidad = client(env.getProperty("IDENTIDAD_URL", "http://127.0.0.1:8083"));
        laboratorios = client(env.getProperty("LABORATORIOS_URL", "http://127.0.0.1:8081"));
        reservas = client(env.getProperty("RESERVAS_URL", "http://127.0.0.1:8082"));
        internalKey = env.getRequiredProperty("CLAB_INTERNAL_KEY");
        if (internalKey.length() < 32) throw new IllegalArgumentException("La clave interna requiere 32 caracteres");
    }

    static RestClient client(String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public static void main(String[] args) { SpringApplication.run(GatewayApplication.class, args); }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("estado", "UP"); }

    @PostMapping("/api/v1/auth/token")
    public ResponseEntity<String> token(@RequestBody Map<String, Object> credentials) {
        var response = identidad.post().uri("/api/v1/auth/token").body(credentials).retrieve().toEntity(String.class);
        return ResponseEntity.status(response.getStatusCode()).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(response.getBody());
    }

    @GetMapping({"/api/v1/laboratorios/info", "/api/v1/reservas/comunicacion"})
    public ResponseEntity<String> protectedRoute(jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value="Authorization", defaultValue="") String authorization) {
        if (!authorization.startsWith("Bearer ") || authorization.length() <= 7)
            return error(401, "NO_AUTENTICADO");
        Map<?, ?> identity = identidad.post().uri("/internal/auth/verificar")
                .header("X-Clab-Internal-Key", internalKey).header("Authorization", authorization)
                .retrieve().body(Map.class);
        if (identity == null || !"diagnostico:leer".equals(identity.get("scope")))
            return error(403, "NO_AUTORIZADO");
        boolean labs = request.getRequestURI().equals("/api/v1/laboratorios/info");
        return (labs ? laboratorios : reservas).get()
                .uri(labs ? "/api/laboratorios/info" : "/api/reservas/comunicacion")
                .header("Authorization", authorization).retrieve().toEntity(String.class);
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<String> remoteError(RestClientResponseException exception) {
        int status = exception.getStatusCode().value();
        if (status == 401) return error(401, "NO_AUTENTICADO");
        if (status == 403) return error(403, "NO_AUTORIZADO");
        if (status == 400) return error(400, "SOLICITUD_INVALIDA");
        return error(503, "DEPENDENCIA_NO_DISPONIBLE");
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<String> unavailable() { return error(503, "DEPENDENCIA_NO_DISPONIBLE"); }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<String> invalid() { return error(400, "SOLICITUD_INVALIDA"); }

    static ResponseEntity<String> error(int status, String code) {
        var result = ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON);
        if (status == 401) result.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return result.body("{\"codigo\":\"" + code + "\"}");
    }
}
