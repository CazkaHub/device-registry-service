package com.cazka.deviceregistry.common.exception;

import lombok.Getter;

@Getter
public abstract class RegistryException extends RuntimeException {

    private final String errorCode;
    private final int httpStatus;

    protected RegistryException(String errorCode, int httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }
}
