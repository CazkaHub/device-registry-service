package com.cazka.deviceregistry.common.exception;

public class InvalidRequestException extends RegistryException {

    public InvalidRequestException(String errorCode, String message) {
        super(errorCode, 400, message);
    }
}
