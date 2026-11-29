package com.cazka.deviceregistry.device.domain;

public class ProvisionedIotDevice {

    private final String awsThingName;
    private final String awsCertificateId;
    private final String awsCertificateArn;
    private final String awsIotPolicyName;
    private final String deviceCertificatePem;
    private final String privateKeyPem;

    public ProvisionedIotDevice(
            String awsThingName,
            String awsCertificateId,
            String awsCertificateArn,
            String awsIotPolicyName,
            String deviceCertificatePem,
            String privateKeyPem) {
        this.awsThingName = awsThingName;
        this.awsCertificateId = awsCertificateId;
        this.awsCertificateArn = awsCertificateArn;
        this.awsIotPolicyName = awsIotPolicyName;
        this.deviceCertificatePem = deviceCertificatePem;
        this.privateKeyPem = privateKeyPem;
    }

    public String getAwsThingName() {
        return awsThingName;
    }

    public String getAwsCertificateId() {
        return awsCertificateId;
    }

    public String getAwsCertificateArn() {
        return awsCertificateArn;
    }

    public String getAwsIotPolicyName() {
        return awsIotPolicyName;
    }

    public String getDeviceCertificatePem() {
        return deviceCertificatePem;
    }

    public String getPrivateKeyPem() {
        return privateKeyPem;
    }

    @Override
    public String toString() {
        return "ProvisionedIotDevice{awsThingName=" + awsThingName + ", credentials=redacted}";
    }
}
