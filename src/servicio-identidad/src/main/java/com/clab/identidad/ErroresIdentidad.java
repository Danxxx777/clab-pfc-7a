package com.clab.identidad;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ErroresIdentidad {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> rejected(ResponseStatusException error) {
        int status = error.getStatusCode().value();
        String code = status == 400 ? "SOLICITUD_INVALIDA" :
                status == 401 ? "NO_AUTENTICADO" :
                status == 409 ? "CONFLICTO_NEGOCIO" : "NO_AUTORIZADO";
        var response = ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (status == 401) response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return response.body(Map.of("codigo", code));
    }
    @ExceptionHandler({DataAccessException.class, org.springframework.transaction.TransactionException.class})
    ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(503).header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of("codigo", "DEPENDENCIA_NO_DISPONIBLE"));
    }
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> invalid() {
        return ResponseEntity.badRequest().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of("codigo", "SOLICITUD_INVALIDA"));
    }
}
