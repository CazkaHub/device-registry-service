package com.cazka.deviceregistry;

import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.support.TestJwtSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class DeviceRegistryServiceApplicationTests {

    @MockitoBean private AwsIotControlPlanePort awsIotControlPlane;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("cazka.security.jwt.public-key", TestJwtSupport::publicKeyPem);
    }

    @Test
    void contextLoads() {}
}
