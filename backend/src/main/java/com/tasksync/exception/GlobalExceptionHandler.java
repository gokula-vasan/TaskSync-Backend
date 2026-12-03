package com.tasksync.exception;

import com.tasksync.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {
 @ExceptionHandler(ApiException.class) ResponseEntity<ErrorResponse> api(ApiException e, HttpServletRequest r) { return ResponseEntity.status(e.status()).body(new ErrorResponse(false,e.getMessage(),e.code(),Map.of(),Instant.now())); }
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e) { var errors=e.getBindingResult().getFieldErrors().stream().collect(Collectors.toMap(x->x.getField(),x->x.getDefaultMessage(),(a,b)->a)); return ResponseEntity.badRequest().body(new ErrorResponse(false,"Validation failed","VALIDATION_ERROR",errors,Instant.now())); }
 @ExceptionHandler(ConstraintViolationException.class) ResponseEntity<ErrorResponse> constraint(ConstraintViolationException e) { var errors=e.getConstraintViolations().stream().collect(Collectors.toMap(v->v.getPropertyPath().toString(),v->v.getMessage(),(a,b)->a)); return ResponseEntity.badRequest().body(new ErrorResponse(false,"Validation failed","VALIDATION_ERROR",errors,Instant.now())); }
 @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class}) ResponseEntity<ErrorResponse> malformed(Exception e) { return ResponseEntity.badRequest().body(new ErrorResponse(false,"Request body or parameter is invalid","INVALID_REQUEST",Map.of(),Instant.now())); }
 @ExceptionHandler(NoResourceFoundException.class) ResponseEntity<ErrorResponse> missing() { return ResponseEntity.status(404).body(new ErrorResponse(false,"Resource not found","NOT_FOUND",Map.of(),Instant.now())); }
 @ExceptionHandler(OptimisticLockingFailureException.class) ResponseEntity<ErrorResponse> stale() { return ResponseEntity.status(409).body(new ErrorResponse(false,"Task was changed by another request","CONFLICT",Map.of(),Instant.now())); }
 @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<ErrorResponse> duplicate() { return ResponseEntity.status(409).body(new ErrorResponse(false,"Resource conflicts with existing data","CONFLICT",Map.of(),Instant.now())); }
 @ExceptionHandler(Exception.class) ResponseEntity<ErrorResponse> unexpected(Exception e) { return ResponseEntity.internalServerError().body(new ErrorResponse(false,"Unexpected server error","INTERNAL_ERROR",Map.of(),Instant.now())); }
}
