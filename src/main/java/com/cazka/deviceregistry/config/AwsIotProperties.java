package com.cazka.deviceregistry.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aws.iot")
public class AwsIotProperties {

    private String region = "ap-southeast-1";
    private String brokerEndpoint = "localhost.iot.ap-southeast-1.amazonaws.com";
    private int mqttPort = 8883;
    private String defaultPolicyName = "ChargeLockerDeviceStrictPolicy";
    private String rootCaPem = "";

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getBrokerEndpoint() {
        return brokerEndpoint;
    }

    public void setBrokerEndpoint(String brokerEndpoint) {
        this.brokerEndpoint = brokerEndpoint;
    }

    public int getMqttPort() {
        return mqttPort;
    }

    public void setMqttPort(int mqttPort) {
        this.mqttPort = mqttPort;
    }

    public String getDefaultPolicyName() {
        return defaultPolicyName;
    }

    public void setDefaultPolicyName(String defaultPolicyName) {
        this.defaultPolicyName = defaultPolicyName;
    }

    public String getRootCaPem() {
        return rootCaPem;
    }

    public void setRootCaPem(String rootCaPem) {
        this.rootCaPem = rootCaPem;
    }
}
