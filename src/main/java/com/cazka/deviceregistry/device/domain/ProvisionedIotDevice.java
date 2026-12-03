package com.cazka.deviceregistry.device.domain;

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

    public ProvisionedIotDevice(
            String awsThingName,
            String awsCertificateId,
            String awsCertificateArn,
            String awsIotPolicyName,
            String deviceCertificatePem,
            String privateKeyPem,
            String iotEndpoint) {
        this.awsThingName = awsThingName;
        this.awsCertificateId = awsCertificateId;
        this.awsCertificateArn = awsCertificateArn;
        this.awsIotPolicyName = awsIotPolicyName;
        this.deviceCertificatePem = deviceCertificatePem;
        this.privateKeyPem = privateKeyPem;
        this.iotEndpoint = iotEndpoint;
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

    public String getIotEndpoint() {
        return iotEndpoint;
    }

    @Override
    public String toString() {
        return "ProvisionedIotDevice{awsThingName=" + awsThingName + ", credentials=redacted}";
    }
}
