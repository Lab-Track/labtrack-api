package com.labtrack.labtrack.exception;

public class ProjectAlreadyExistsException extends RuntimeException {

    public ProjectAlreadyExistsException(String name) {
        super("Já existe um projeto com o nome: " + name);
    }
}
