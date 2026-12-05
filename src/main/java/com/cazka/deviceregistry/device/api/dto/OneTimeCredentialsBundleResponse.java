package com.cazka.deviceregistry.device.api.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OneTimeCredentialsBundleResponse {

    private String awsThingName;
    private String mqttBrokerEndpoint;
    private int mqttPort;
    private String rootCaPem;
    private String deviceCertificatePem;
    private String privateKeyPem;

    @Override
    public String toString() {
        return "OneTimeCredentialsBundleResponse{"
                + "awsThingName='"
                + awsThingName
                + '\''
                + ", mqttBrokerEndpoint='"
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
