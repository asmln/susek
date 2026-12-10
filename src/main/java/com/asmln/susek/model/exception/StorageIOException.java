package com.asmln.susek.model.exception;

public class StorageIOException extends StorageException {
    public StorageIOException(String message, Exception e) {
        super(message, e);
    }
}
