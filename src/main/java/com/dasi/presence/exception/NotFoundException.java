package com.dasi.presence.exception;

/**
 * Exception levée lorsqu'une ressource demandée est introuvable en base de données.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public NotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
