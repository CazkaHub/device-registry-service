package com.cazka.deviceregistry.common.exception;

public class ConflictException extends RegistryException {

    public ConflictException(String errorCode, String message) {
        super(errorCode, 409, message);
    }
}
