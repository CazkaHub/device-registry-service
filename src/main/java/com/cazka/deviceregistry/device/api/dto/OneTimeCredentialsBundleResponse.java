package com.cazka.deviceregistry.device.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class OneTimeCredentialsBundleResponse {

    private String deviceId;
    private String iotEndpoint;
    private String certPem;
    private String privKey;
    private String mqttBrokerEndpoint;
    private int mqttPort;
    private String rootCaPem;
    private String deviceCertificatePem;
    private String privateKeyPem;

    public OneTimeCredentialsBundleResponse(
            String mqttBrokerEndpoint,
            int mqttPort,
            String rootCaPem,
            String deviceCertificatePem,
            String privateKeyPem) {
        this(null, mqttBrokerEndpoint, mqttPort, rootCaPem, deviceCertificatePem, privateKeyPem);
    }

    public OneTimeCredentialsBundleResponse(
            String deviceId,
            String mqttBrokerEndpoint,
            int mqttPort,
            String rootCaPem,
            String deviceCertificatePem,
            String privateKeyPem) {
        this.deviceId = deviceId;
        this.iotEndpoint = mqttBrokerEndpoint;
        this.certPem = deviceCertificatePem;
        this.privKey = privateKeyPem;
        this.mqttBrokerEndpoint = mqttBrokerEndpoint;
        this.mqttPort = mqttPort;
        this.rootCaPem = rootCaPem;
        this.deviceCertificatePem = deviceCertificatePem;
        this.privateKeyPem = privateKeyPem;
    }

    @Override
    public String toString() {
        return "OneTimeCredentialsBundleResponse{"
                + "deviceId='"
                + deviceId
                + '\''
                + ", iotEndpoint='"
                + iotEndpoint
                + '\''
                + ", mqttBrokerEndpoint='"
                + mqttBrokerEndpoint
                + '\''
                + ", mqttPort="
                + mqttPort
                + ", rootCaPem='[REDACTED]'"
                + ", deviceCertificatePem='[REDACTED]'"
                + ", privateKeyPem='[REDACTED]'"
                + ", certPem='[REDACTED]'"
                + ", privKey='[REDACTED]'"
                + '}';
    }
}
