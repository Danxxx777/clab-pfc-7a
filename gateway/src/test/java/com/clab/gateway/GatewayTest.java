package com.clab.gateway;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GatewayTest {
    HttpServer server;
    MockMvc http;
    int identityStatus = 200;
    int downstreamStatus = 200;
    String scope = "diagnostico:leer";
    String backendMethod;
    String backendQuery;
    String backendKey;
    String backendRawQuery;
    String backendPath;
    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            boolean identity = exchange.getRequestURI().getPath().startsWith("/internal/");
            String body = identity ? "{\"usuario\":\"test\",\"scope\":\"" + scope + "\"}" :
                    "{\"servicio\":\"laboratorios\",\"mensaje\":\"prueba\"}";
            if (!identity) {
                backendMethod = exchange.getRequestMethod();
                backendQuery = exchange.getRequestURI().getQuery();
                backendRawQuery = exchange.getRequestURI().getRawQuery();
                backendKey = exchange.getRequestHeaders().getFirst("Idempotency-Key");
                backendPath = exchange.getRequestURI().getPath();
                exchange.getRequestBody().readAllBytes();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            int status = identity ? identityStatus : downstreamStatus;
            exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
            if (status == 204) { exchange.close(); return; }
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        var env = new MockEnvironment().withProperty("IDENTIDAD_URL", url)
                .withProperty("LABORATORIOS_URL", url).withProperty("RESERVAS_URL", url)
                .withProperty("CLAB_INTERNAL_KEY", java.util.UUID.randomUUID().toString());
        http = MockMvcBuilders.standaloneSetup(new GatewayApplication(env)).build();
    }
    @AfterEach void stop() { server.stop(0); }
    @Test void reenviaRenovacionSinPedirAccessToken() throws Exception {
        http.perform(post("/api/v1/auth/renovaciones").contentType("application/json")
                .content("{\"refresh_token\":\"ejemplo\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        org.junit.jupiter.api.Assertions.assertEquals("/api/v1/auth/renovaciones", backendPath);
    }
    @Test void cierreSinTokenDa401YConTokenReenviaDelete() throws Exception {
        http.perform(delete("/api/v1/auth/sesion")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
        downstreamStatus = 204;
        http.perform(delete("/api/v1/auth/sesion").header("Authorization", "Bearer prueba"))
                .andExpect(status().isNoContent()).andExpect(content().string(""))
                .andExpect(header().string("Cache-Control", "no-store"));
        org.junit.jupiter.api.Assertions.assertEquals("DELETE", backendMethod);
        org.junit.jupiter.api.Assertions.assertEquals("/api/v1/auth/sesion", backendPath);
    }
    @Test void sinTokenDevuelve401() throws Exception {
        http.perform(get("/api/v1/laboratorios/info")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }
    @Test void reenviaConAutorizacion() throws Exception {
        http.perform(get("/api/v1/laboratorios/info").header("Authorization", "Bearer prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.servicio").value("laboratorios"));
    }
    @Test void dependenciaCaidaDevuelve503() throws Exception {
        downstreamStatus = 503;
        http.perform(get("/api/v1/reservas/comunicacion").header("Authorization", "Bearer prueba"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("DEPENDENCIA_NO_DISPONIBLE"));
    }
    @Test void identidadNoDisponibleNoAutoriza() throws Exception {
        identityStatus = 503;
        http.perform(get("/api/v1/reservas/comunicacion").header("Authorization", "Bearer prueba"))
                .andExpect(status().isServiceUnavailable());
    }
    @Test void tokenRechazadoNoAutoriza() throws Exception {
        identityStatus = 401;
        http.perform(get("/api/v1/reservas/comunicacion").header("Authorization", "Bearer prueba"))
                .andExpect(status().isUnauthorized());
    }
    @Test void aplicaLimiteSinAfectarSalud() throws Exception {
        var env = new MockEnvironment().withProperty("GATEWAY_REQUESTS_PER_MINUTE", "1")
                .withProperty("CLAB_INTERNAL_KEY", java.util.UUID.randomUUID().toString());
        var limited = MockMvcBuilders.standaloneSetup(new GatewayApplication(env))
                .addFilters(new LimiteFilter(env)).build();
        limited.perform(get("/api/inexistente"));
        limited.perform(get("/api/inexistente")).andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
        limited.perform(get("/health")).andExpect(status().isOk());
    }
    @Test void diagnosticoFuncionaConVariosPermisos() throws Exception {
        scope = "diagnostico:leer laboratorios:leer";
        http.perform(get("/api/v1/reservas/comunicacion").header("Authorization", "Bearer prueba"))
                .andExpect(status().isOk());
    }
    @Test void diagnosticoNoAutorizaEscrituraDeCatalogo() throws Exception {
        http.perform(post("/api/v1/laboratorios").header("Authorization", "Bearer prueba")
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
    }
    @Test void reenviaQueryYAdmitePatch() throws Exception {
        scope = "diagnostico:leer laboratorios:leer laboratorios:gestionar";
        http.perform(get("/api/v1/laboratorios?page=2&size=5").header("Authorization", "Bearer prueba"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals("page=2&size=5", backendQuery);
        http.perform(patch("/api/v1/laboratorios/1").header("Authorization", "Bearer prueba")
                .contentType("application/json").content("{\"capacidad\":25}")).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals("PATCH", backendMethod);
    }
    @Test void conserva404Y409DelCatalogo() throws Exception {
        scope = "diagnostico:leer laboratorios:leer";
        downstreamStatus = 404;
        http.perform(get("/api/v1/laboratorios/999").header("Authorization", "Bearer prueba"))
                .andExpect(status().isNotFound());
        downstreamStatus = 409;
        http.perform(get("/api/v1/laboratorios/999").header("Authorization", "Bearer prueba"))
                .andExpect(status().isConflict());
    }
    @Test void reenviaClaveDeReservaYNoAutorizaConPermisoDeCatalogo() throws Exception {
        scope = "laboratorios:gestionar";
        http.perform(post("/api/v1/reservas").header("Authorization", "Bearer prueba")
                .header("Idempotency-Key", "intento-001").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        scope = "reservas:crear";
        http.perform(post("/api/v1/reservas").header("Authorization", "Bearer prueba")
                .header("Idempotency-Key", "intento-001").contentType("application/json").content("{}"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals("intento-001", backendKey);
    }
    @Test void noRecodificaZonaHorariaYaEscapada() throws Exception {
        scope = "reservas:leer";
        http.perform(get(java.net.URI.create("/api/v1/disponibilidades?inicio=2027-01-01T10%3A00%3A00%2B00%3A00"))
                .header("Authorization", "Bearer prueba")).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertTrue(backendRawQuery.contains("%2B"));
        org.junit.jupiter.api.Assertions.assertFalse(backendRawQuery.contains("%252B"));
    }
}
