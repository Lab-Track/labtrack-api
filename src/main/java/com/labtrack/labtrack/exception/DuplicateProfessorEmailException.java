package com.labtrack.labtrack.exception;

public class DuplicateProfessorEmailException extends RuntimeException {

    public DuplicateProfessorEmailException(String email) {
        super("E-mail já cadastrado: " + email);
    }
}
