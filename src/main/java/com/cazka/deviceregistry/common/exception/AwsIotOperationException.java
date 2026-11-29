package com.cazka.deviceregistry.common.exception;

public class AwsIotOperationException extends RegistryException {

    public AwsIotOperationException(String errorCode, String message) {
        super(errorCode, 502, message);
    }
}
