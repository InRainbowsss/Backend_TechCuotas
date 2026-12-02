package upc.demo.Config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte cualquier error en un JSON {status, error, mensaje, fecha} para el frontend.
 * Los mensajes de los triggers de la BD (RAISE EXCEPTION) también llegan al usuario.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>> negocio(BusinessException e) {
        return respuesta(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(NotFoundException e) {
        return respuesta(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Errores de la BD: violaciones de CHECK, UNIQUE o mensajes de los triggers. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> general(Exception e) {
        Throwable raiz = e;
        while (raiz.getCause() != null && raiz.getCause() != raiz) {
            raiz = raiz.getCause();
        }
        String nombre = raiz.getClass().getName();
        if (nombre.startsWith("org.postgresql") || nombre.contains("SQL")) {
            return respuesta(HttpStatus.BAD_REQUEST, limpiarMensajeBd(raiz.getMessage()));
        }
        if (e instanceof org.springframework.http.converter.HttpMessageNotReadableException) {
            return respuesta(HttpStatus.BAD_REQUEST, "El formato de los datos enviados no es válido (revise fechas y números).");
        }
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error inesperado: " + raiz.getMessage());
    }

    private String limpiarMensajeBd(String mensaje) {
        if (mensaje == null) {
            return "Error en la base de datos.";
        }
        String m = mensaje.replaceFirst("^ERROR:\\s*", "");
        int corte = m.indexOf("\n");
        if (corte > 0) {
            m = m.substring(0, corte);
        }
        int donde = m.indexOf("  Where:");
        if (donde > 0) {
            m = m.substring(0, donde);
        }
        return m.trim();
    }

    private ResponseEntity<Map<String, Object>> respuesta(HttpStatus status, String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", status.value());
        cuerpo.put("error", status.getReasonPhrase());
        cuerpo.put("mensaje", mensaje);
        cuerpo.put("fecha", LocalDateTime.now().toString());
        return ResponseEntity.status(status).body(cuerpo);
    }
}
