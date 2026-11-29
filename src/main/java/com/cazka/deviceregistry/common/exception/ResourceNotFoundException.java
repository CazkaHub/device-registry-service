package com.cazka.deviceregistry.common.exception;

public class ResourceNotFoundException extends RegistryException {

    public ResourceNotFoundException(String errorCode, String message) {
        super(errorCode, 404, message);
    }
}
