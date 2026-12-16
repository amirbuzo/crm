package com.infocrm.ai;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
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
    return ResponseEntity.status(503).body(Map.of("message", "CRM read access is unavailable"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception error) {
    return ResponseEntity.status(503)
        .body(Map.of("message", "Assistant could not complete this request"));
  }
}
