package com.electricity.billing.web;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts validation and deserialization failures into clean JSON errors for
 * the dashboard. This keeps controllers free of try/catch blocks and guarantees
 * that invalid input never produces a bill.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /** Field validation failures from {@code @Valid} request bodies. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> fieldErrors.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        return error(HttpStatus.BAD_REQUEST, "Please correct the highlighted fields.", fieldErrors);
    }

    /**
     * Malformed JSON or type mismatches. With {@code accept-float-as-int=false}
     * (see application.properties) a non-integer "units" value such as 250.5
     * lands here, so we can give the exact message the original console app
     * printed: units must be a whole number.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getCause();
        if (cause instanceof InvalidFormatException ife && isUnitsField(ife)) {
            return error(HttpStatus.BAD_REQUEST,
                    "Units must be a whole number. Decimal or non-numeric values are not allowed.",
                    Map.of("units", "Units must be a whole number"));
        }
        return error(HttpStatus.BAD_REQUEST,
                "Malformed request. Please check the values you entered.", Map.of());
    }

    /** Anything unexpected - never leak stack traces to the client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR,
                "Unexpected server error. Please try again.", Map.of());
    }

    private static boolean isUnitsField(InvalidFormatException ife) {
        Class<?> targetType = ife.getTargetType();
        boolean numericTarget = targetType == Integer.class || targetType == int.class
                || targetType == Long.class || targetType == long.class;
        if (!numericTarget) {
            return false;
        }
        // The path looks like ["units"] (or ends with it for nested bodies).
        var refs = ife.getPath();
        return refs == null || refs.isEmpty()
                || "units".equals(refs.get(refs.size() - 1).getFieldName());
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String message,
                                                             Map<String, String> fieldErrors) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("fieldErrors", fieldErrors);
        return ResponseEntity.status(status).body(body);
    }
}
