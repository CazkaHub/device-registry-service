package com.cazka.deviceregistry.common.exception;

public abstract class RegistryException extends RuntimeException {

    private final String errorCode;
    private final int httpStatus;

    protected RegistryException(String errorCode, int httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
