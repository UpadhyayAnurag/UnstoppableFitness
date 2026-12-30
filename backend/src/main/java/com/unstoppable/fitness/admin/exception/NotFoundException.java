package com.unstoppable.fitness.admin.exception;

/** Missing record, reaches the caller as HTTP 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String what) {
        super(what + " not found");
    }
}
