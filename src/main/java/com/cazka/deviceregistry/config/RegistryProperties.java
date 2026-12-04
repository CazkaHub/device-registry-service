package com.cazka.deviceregistry.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@ConfigurationProperties(prefix = "cazka")
public class RegistryProperties {

    private final Security security = new Security();
    private final RegistryConfig registry = new RegistryConfig();

    @Getter
    public static class Security {

        private final Jwt jwt = new Jwt();
    }

    @Getter
    @Setter
    public static class Jwt {

        private String issuer = "cazka-auth-service";
        private String publicKey;
    }

    @Getter
    @Setter
    public static class RegistryConfig {

        private int defaultPageSize = 20;
        private int maxPageSize = 100;
        private String thingNamePrefix = "cazka-esp32-";
        private boolean awsIotControlPlaneEnabled = true;
    }
}
