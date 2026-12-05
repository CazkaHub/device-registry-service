package com.cazka.deviceregistry.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "aws.iot")
public class AwsIotProperties {

    public static final String DEVICE_POLICY_NAME = "ChargeLocker-Device-Policy";

    private String region = "ap-southeast-1";
    private String brokerEndpoint = "localhost.iot.ap-southeast-1.amazonaws.com";
    private int mqttPort = 8883;
    private String defaultPolicyName = DEVICE_POLICY_NAME;
    private String rootCaPem = "";
    private String rootCaPath = "classpath:certs/AmazonRootCA1.pem";
}
