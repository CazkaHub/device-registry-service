package com.cazka.deviceregistry.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cazka")
public class RegistryProperties {

    private final Security security = new Security();
    private final RegistryConfig registry = new RegistryConfig();

    public Security getSecurity() {
        return security;
    }

    public RegistryConfig getRegistry() {
        return registry;
    }

    public static class Security {

        private final Jwt jwt = new Jwt();

        public Jwt getJwt() {
            return jwt;
        }
    }

    public static class Jwt {

        private String issuer = "cazka-auth-service";
        private String publicKey;

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getPublicKey() {
            return publicKey;
        }

        public void setPublicKey(String publicKey) {
            this.publicKey = publicKey;
        }
    }

    public static class RegistryConfig {

        private int defaultPageSize = 20;
        private int maxPageSize = 100;
        private String thingNamePrefix = "cazka-esp32-";
        private boolean awsIotControlPlaneEnabled = true;

        public int getDefaultPageSize() {
            return defaultPageSize;
        }

        public void setDefaultPageSize(int defaultPageSize) {
            this.defaultPageSize = defaultPageSize;
        }

        public int getMaxPageSize() {
            return maxPageSize;
        }

        public void setMaxPageSize(int maxPageSize) {
            this.maxPageSize = maxPageSize;
        }

        public String getThingNamePrefix() {
            return thingNamePrefix;
        }

        public void setThingNamePrefix(String thingNamePrefix) {
            this.thingNamePrefix = thingNamePrefix;
        }

        public boolean isAwsIotControlPlaneEnabled() {
            return awsIotControlPlaneEnabled;
        }

        public void setAwsIotControlPlaneEnabled(boolean awsIotControlPlaneEnabled) {
            this.awsIotControlPlaneEnabled = awsIotControlPlaneEnabled;
        }
    }
}
