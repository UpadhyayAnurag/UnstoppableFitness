package com.unstoppable.fitness.admin.exception;

/** Rule violation that should reach the caller as HTTP 400. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
