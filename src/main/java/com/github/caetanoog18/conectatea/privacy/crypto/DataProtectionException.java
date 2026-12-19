package com.github.caetanoog18.conectatea.privacy.crypto;

public final class DataProtectionException extends RuntimeException {
    public DataProtectionException(String message) {
        super(message);
    }

    public DataProtectionException(String message, Throwable cause) {
        super(message, cause);
    }
}