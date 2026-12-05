package com.clab.laboratorios;

import java.io.IOException;
import java.util.Map;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.client.*;
import org.springframework.web.filter.OncePerRequestFilter;

public class AutorizacionFilter extends OncePerRequestFilter {
    private final RestClient identidad;
    private final String key;
    public AutorizacionFilter(RestClient identidad, String key) {
        this.identidad = identidad;
        this.key = key;
        if (key.length() < 32) throw new IllegalArgumentException("Clave interna insuficiente");
    }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = request.getHeader("Authorization");
        if (token == null || !token.startsWith("Bearer ") || token.length() <= 7) {
            reject(response, 401, "NO_AUTENTICADO"); return;
        }
        try {
            Map<?, ?> result = identidad.post().uri("/internal/auth/verificar")
                    .header("X-Clab-Internal-Key", key).header("Authorization", token)
                    .retrieve().body(Map.class);
            String required = request.getRequestURI().startsWith("/api/v1/laboratorios")
                    ? ("GET".equals(request.getMethod()) ? "laboratorios:leer" : "laboratorios:gestionar")
                    : "diagnostico:leer";
            if (result == null || !(result.get("scope") instanceof String scope) ||
                    !java.util.Arrays.asList(scope.split("\\s+")).contains(required)) {
                reject(response, 403, "NO_AUTORIZADO"); return;
            }
            request.setAttribute("clab.usuario", result.get("usuario"));
            request.setAttribute("clab.permisos", java.util.Set.copyOf(java.util.Arrays.asList(scope.split("\\s+"))));
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            reject(response, status == 401 ? 401 : 503,
                    status == 401 ? "NO_AUTENTICADO" : "DEPENDENCIA_NO_DISPONIBLE"); return;
        } catch (RestClientException error) {
            reject(response, 503, "DEPENDENCIA_NO_DISPONIBLE"); return;
        }
        chain.doFilter(request, response);
    }
    private static void reject(HttpServletResponse response, int status, String code) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        if (status == 401) response.setHeader("WWW-Authenticate", "Bearer");
        response.getWriter().write("{\"codigo\":\"" + code + "\"}");
    }
}
