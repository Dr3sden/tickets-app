package com.duocuc.tickets_app.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import java.io.IOException;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> datosInvalidos(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> errorHttp(ResponseStatusException e) {
        return error(e.getStatusCode(), e.getReason());
    }

    @ExceptionHandler(SdkException.class)
    public ResponseEntity<?> errorAws(SdkException e) {
        log.warn("Error en operacion AWS", e);
        if (e instanceof S3Exception s3 && s3.statusCode() == 404)
            return error(HttpStatus.NOT_FOUND, "Objeto no encontrado en S3");
        return error(HttpStatus.BAD_GATEWAY, "No fue posible completar la operacion AWS");
    }

    @ExceptionHandler(IOException.class)
    public ResponseEntity<?> errorArchivo(IOException e) {
        log.warn("Error de archivo", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "No fue posible procesar el archivo");
    }

    private ResponseEntity<?> error(HttpStatusCode status, String mensaje) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(),
                "mensaje", mensaje == null ? "Error de solicitud" : mensaje));
    }
}
