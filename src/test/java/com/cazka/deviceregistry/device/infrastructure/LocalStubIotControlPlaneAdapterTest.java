package com.cazka.deviceregistry.device.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class LocalStubIotControlPlaneAdapterTest {

    @Test
    void provisionDeviceAlwaysEnforcesChargeLockerDevicePolicy() {
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setDefaultPolicyName("ChargeLockerDeviceStrictPolicy");
        RegistryProperties registryProperties = new RegistryProperties();

        LocalStubIotControlPlaneAdapter adapter = new LocalStubIotControlPlaneAdapter();
        ReflectionTestUtils.setField(adapter, "awsIotProperties", awsIotProperties);
        ReflectionTestUtils.setField(adapter, "registryProperties", registryProperties);

        ProvisionedIotDevice result = adapter.provisionDevice(UUID.randomUUID());

        assertThat(result.getAwsIotPolicyName()).isEqualTo("ChargeLocker-Device-Policy");
    }
}
