package com.asmln.susek.model.exception;

public class ProjectFileNotFoundException extends RuntimeException {
    public ProjectFileNotFoundException(String str) {
        super("ProjectFile не найден: " + str);
    }
}
