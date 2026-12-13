package com.dasi.presence.exception;

/**
 * Exception levée lors d'un échec d'authentification (identifiants invalides, compte inactif, session absente).
 */
public class AuthenticationException extends RuntimeException {

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
