package com.clab.laboratorios;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes = CatalogoController.class)
@Profile("e2")
public class ErroresCatalogo {
    @ExceptionHandler(CatalogoError.class)
    ResponseEntity<Map<String, String>> catalogo(CatalogoError error) {
        var response = ResponseEntity.status(error.status());
        if (error.status() == 401) response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return response.body(Map.of("codigo", error.code()));
    }
    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> invalid() {
        return ResponseEntity.badRequest().body(Map.of("codigo", "SOLICITUD_INVALIDA"));
    }
    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(503).body(Map.of("codigo", "DEPENDENCIA_NO_DISPONIBLE"));
    }
}
