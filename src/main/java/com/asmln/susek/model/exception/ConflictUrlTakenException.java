package com.asmln.susek.model.exception;

public class ConflictUrlTakenException extends RuntimeException {
    public ConflictUrlTakenException(String urlStr) {
        super("URL уже занят: " + urlStr);
    }
}
