package com.clab.gateway;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Ventana fija global por proceso: no equivale a una cuota distribuida. */
@Component
public class LimiteFilter extends OncePerRequestFilter {
    private final int maximum;
    private long window = System.nanoTime();
    private int count;
    public LimiteFilter(Environment env) {
        maximum = env.getProperty("GATEWAY_REQUESTS_PER_MINUTE", Integer.class, 120);
        if (maximum < 1) throw new IllegalArgumentException("El límite debe ser positivo");
    }
    private synchronized boolean allowed() {
        long now = System.nanoTime();
        if (now - window >= 60_000_000_000L) { window = now; count = 0; }
        return ++count <= maximum;
    }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!allowed()) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("application/json");
            response.getWriter().write("{\"codigo\":\"LIMITE_EXCEDIDO\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
