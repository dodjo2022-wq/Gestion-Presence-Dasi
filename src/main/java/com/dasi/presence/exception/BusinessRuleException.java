package com.dasi.presence.exception;

/**
 * Exception levée lorsqu'une règle métier ou une contrainte d'intégrité est violée.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
