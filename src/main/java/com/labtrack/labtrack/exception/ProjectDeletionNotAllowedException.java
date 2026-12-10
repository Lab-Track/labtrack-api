package com.labtrack.labtrack.exception;

public class ProjectDeletionNotAllowedException extends RuntimeException {

    public ProjectDeletionNotAllowedException(String message) {
        super(message);
    }
}
