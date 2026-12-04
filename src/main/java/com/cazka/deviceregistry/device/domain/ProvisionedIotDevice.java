package com.cazka.deviceregistry.device.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class ProvisionedIotDevice {

    private final String awsThingName;
    private final String awsCertificateId;
    private final String awsCertificateArn;
    private final String awsIotPolicyName;
    private final String deviceCertificatePem;
    private final String privateKeyPem;
    private final String iotEndpoint;

    public ProvisionedIotDevice(
            String awsThingName,
            String awsCertificateId,
            String awsCertificateArn,
            String awsIotPolicyName,
            String deviceCertificatePem,
            String privateKeyPem) {
        this(
                awsThingName,
                awsCertificateId,
                awsCertificateArn,
                awsIotPolicyName,
                deviceCertificatePem,
                privateKeyPem,
                null);
    }

    @Override
    public String toString() {
        return "ProvisionedIotDevice{awsThingName=" + awsThingName + ", credentials=redacted}";
    }
}
