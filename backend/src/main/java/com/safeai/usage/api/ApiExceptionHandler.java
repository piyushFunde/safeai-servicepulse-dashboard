package com.safeai.usage.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail invalidDate(MethodArgumentTypeMismatchException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Use YYYY-MM-DD for the '" + ex.getName() + "' date.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail invalidRange(ResponseStatusException ex) {
        return ex.getBody();
    }
}
