package com.infocrm.ai;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class ApiErrors {
  private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);
  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> known(ResponseStatusException error) {
    var response = ResponseEntity.status(error.getStatusCode());
    if (error.getStatusCode().value() == 429) response.header("Retry-After", "5");
    return response.body(
        Map.of("message", error.getReason() == null ? "Request rejected" : error.getReason()));
  }

  @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
  ResponseEntity<?> invalid(Exception error) {
    return ResponseEntity.badRequest().body(Map.of("message", "Invalid chat request"));
  }

  @ExceptionHandler(DataAccessException.class)
  ResponseEntity<?> database(Exception error) {
    Throwable cause = error;
    while (cause.getCause() != null) cause = cause.getCause();
    // Log only the driver error class and SQL state; never log SQL parameters or CRM rows.
    String sqlState = cause instanceof java.sql.SQLException sql ? sql.getSQLState() : "unknown";
    log.error("CRM database read failed: {} SQLSTATE {}", cause.getClass().getSimpleName(), sqlState);
    return ResponseEntity.status(503).body(Map.of("message", "CRM read access is unavailable"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception error) {
    return ResponseEntity.status(503)
        .body(Map.of("message", "Assistant could not complete this request"));
  }
}
