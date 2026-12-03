package com.labtrack.labtrack.exception;

public class LoanUpdateNotAllowedException extends RuntimeException {

    public LoanUpdateNotAllowedException(String message) {
        super(message);
    }
}
