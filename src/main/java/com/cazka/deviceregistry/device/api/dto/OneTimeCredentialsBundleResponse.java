package com.cazka.deviceregistry.device.api.dto;

public class OneTimeCredentialsBundleResponse {

    private String mqttBrokerEndpoint;
    private int mqttPort;
    private String rootCaPem;
    private String deviceCertificatePem;
    private String privateKeyPem;

    public OneTimeCredentialsBundleResponse() {}

    public OneTimeCredentialsBundleResponse(
            String mqttBrokerEndpoint,
            int mqttPort,
            String rootCaPem,
            String deviceCertificatePem,
            String privateKeyPem) {
        this.mqttBrokerEndpoint = mqttBrokerEndpoint;
        this.mqttPort = mqttPort;
        this.rootCaPem = rootCaPem;
        this.deviceCertificatePem = deviceCertificatePem;
        this.privateKeyPem = privateKeyPem;
    }

    public String getMqttBrokerEndpoint() {
        return mqttBrokerEndpoint;
    }

    public void setMqttBrokerEndpoint(String mqttBrokerEndpoint) {
        this.mqttBrokerEndpoint = mqttBrokerEndpoint;
    }

    public int getMqttPort() {
        return mqttPort;
    }

    public void setMqttPort(int mqttPort) {
        this.mqttPort = mqttPort;
    }

    public String getRootCaPem() {
        return rootCaPem;
    }

    public void setRootCaPem(String rootCaPem) {
        this.rootCaPem = rootCaPem;
    }

    public String getDeviceCertificatePem() {
        return deviceCertificatePem;
    }

    public void setDeviceCertificatePem(String deviceCertificatePem) {
        this.deviceCertificatePem = deviceCertificatePem;
    }

    public String getPrivateKeyPem() {
        return privateKeyPem;
    }

    public void setPrivateKeyPem(String privateKeyPem) {
        this.privateKeyPem = privateKeyPem;
    }

    @Override
    public String toString() {
        return "OneTimeCredentialsBundleResponse{"
                + "mqttBrokerEndpoint='"
                + mqttBrokerEndpoint
                + '\''
                + ", mqttPort="
                + mqttPort
                + ", rootCaPem='[REDACTED]'"
                + ", deviceCertificatePem='[REDACTED]'"
                + ", privateKeyPem='[REDACTED]'"
                + '}';
    }
}
