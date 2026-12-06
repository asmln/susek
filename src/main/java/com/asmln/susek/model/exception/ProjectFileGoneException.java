package com.asmln.susek.model.exception;

public class ProjectFileGoneException extends RuntimeException {
    public ProjectFileGoneException(String str) {
        super("ProjectFile удалён: " + str);
    }
}
