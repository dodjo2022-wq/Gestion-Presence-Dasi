package com.dasi.presence.exception;

/**
 * Exception levée lorsqu'un utilisateur authentifié ne dispose pas des droits requis pour l'opération.
 */
public class AuthorizationException extends RuntimeException {

    public AuthorizationException(String message) {
        super(message);
    }

    public AuthorizationException(String message, Throwable cause) {
        super(message, cause);
    }
}
