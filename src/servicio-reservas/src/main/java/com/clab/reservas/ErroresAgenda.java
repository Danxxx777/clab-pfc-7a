package com.clab.reservas;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

@RestControllerAdvice
@Profile("e2")
public class ErroresAgenda {
    @ExceptionHandler(AgendaError.class)
    public ResponseEntity<Map<String, Object>> domain(AgendaError error) {
        var body = new LinkedHashMap<String, Object>();
        body.put("codigo", error.code);
        if (error.status == 409) body.put("alternativas", List.of());
        return ResponseEntity.status(error.status).body(body);
    }
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Map<String, Object>> remote(RestClientResponseException error) {
        int status = error.getStatusCode().value();
        return domain(new AgendaError(Set.of(401, 403, 404, 409).contains(status) ? status : 503,
                switch (status) {
                    case 401 -> "NO_AUTENTICADO";
                    case 403 -> "NO_AUTORIZADO";
                    case 404 -> "RECURSO_NO_ENCONTRADO";
                    case 409 -> "CONFLICTO_NEGOCIO";
                    default -> "DEPENDENCIA_NO_DISPONIBLE";
                }));
    }
    @ExceptionHandler({ResourceAccessException.class, org.springframework.dao.DataAccessException.class})
    public ResponseEntity<Map<String, Object>> unavailable() {
        return domain(new AgendaError(503, "DEPENDENCIA_NO_DISPONIBLE"));
    }
    @ExceptionHandler({java.time.DateTimeException.class, IllegalArgumentException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> invalid() { return domain(new AgendaError(400, "SOLICITUD_INVALIDA")); }
}
