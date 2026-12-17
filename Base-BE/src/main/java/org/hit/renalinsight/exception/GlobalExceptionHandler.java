package org.hit.renalinsight.exception;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    ProblemDetail api(ApiException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        detail.setTitle(exception.status().getReasonPhrase()); detail.setType(URI.create("about:blank"));
        if (!exception.errors().isEmpty()) detail.setProperty("errors", exception.errors());
        return detail;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        detail.setTitle("Validation failed");
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        detail.setProperty("errors", errors);
        return detail;
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ProblemDetail forbidden(Exception exception) {return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,"Access denied");}
    @ExceptionHandler(org.springframework.beans.BeanInstantiationException.class)
    ProblemDetail filterConstruction(org.springframework.beans.BeanInstantiationException exception) {
        if(exception.getCause() instanceof ApiException cause) return api(cause);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Invalid filter parameters");
    }
    @ExceptionHandler(org.springframework.validation.BindException.class)
    ProblemDetail filterBinding(org.springframework.validation.BindException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Invalid filter parameter type or time format. Use ISO-8601 timestamps.");
    }
    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    ProblemDetail malformed(Exception exception) {return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Invalid JSON or field type");}
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ProblemDetail oversized(Exception exception) {return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,"Upload maximum is 5 MB");}
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected server error occurred");
    }
}
