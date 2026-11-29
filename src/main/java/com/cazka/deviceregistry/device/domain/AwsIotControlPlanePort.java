package com.cazka.deviceregistry.device.domain;

import java.util.UUID;

public interface AwsIotControlPlanePort {

    ProvisionedIotDevice provisionDevice(UUID deviceId);

    void revokeCertificate(String awsCertificateId);

    void cleanupProvisionedDevice(ProvisionedIotDevice provisioned);
}
