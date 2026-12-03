package com.labtrack.labtrack.exception;

public class StudentDeletionNotAllowedException extends RuntimeException {

    public StudentDeletionNotAllowedException(String message) {
        super(message);
    }
}
