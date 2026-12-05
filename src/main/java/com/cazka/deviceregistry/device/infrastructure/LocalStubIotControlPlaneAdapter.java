package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development stub adapter when {@code cazka.registry.aws-iot-control-plane-enabled=false}.
 * Allows locker/device provisioning, replacement, and revocation testing without live AWS IAM
 * credentials. Production always uses {@link AwsSdkIotControlPlaneAdapter}.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cazka.registry.aws-iot-control-plane-enabled", havingValue = "false")
public class LocalStubIotControlPlaneAdapter implements AwsIotControlPlanePort {

    @Autowired private AwsIotProperties awsIotProperties;
    @Autowired private RegistryProperties registryProperties;

    @Override
    public ProvisionedIotDevice provisionDevice(UUID deviceId) {
        String thingName = registryProperties.getRegistry().getThingNamePrefix() + deviceId;
        String certId = UUID.randomUUID().toString().replace("-", "");
        String certArn =
                "arn:aws:iot:" + awsIotProperties.getRegion() + ":000000000000:cert/" + certId;
        String configuredPolicy = awsIotProperties.getDefaultPolicyName();
        if (configuredPolicy != null
                && !configuredPolicy.isBlank()
                && !AwsIotProperties.DEVICE_POLICY_NAME.equals(configuredPolicy.trim())) {
            log.warn(
                    "Ignoring configured aws.iot.default-policy-name='{}' in local stub; enforcing '{}'",
                    configuredPolicy.trim(),
                    AwsIotProperties.DEVICE_POLICY_NAME);
        }
        String policyName = AwsIotProperties.DEVICE_POLICY_NAME;

        log.warn(
                "Local IoT stub mode is active (cazka.registry.aws-iot-control-plane-enabled=false); dummy credentials generated for thingName={} CANNOT connect to AWS IoT Core",
                thingName);

        String stubCertPem =
                "-----BEGIN CERTIFICATE-----\nLOCAL_DEV_STUB_CERTIFICATE_"
                        + certId
                        + "\n-----END CERTIFICATE-----\n";
        String stubPrivateKeyPem =
                "-----BEGIN RSA PRIVATE KEY-----\nLOCAL_DEV_STUB_PRIVATE_KEY_"
                        + certId
                        + "\n-----END RSA PRIVATE KEY-----\n";

        return new ProvisionedIotDevice(
                thingName, certId, certArn, policyName, stubCertPem, stubPrivateKeyPem);
    }

    @Override
    public void revokeCertificate(String awsCertificateId) {
        log.warn("Local IoT stub revoking certificateId={}", awsCertificateId);
    }

    @Override
    public void cleanupProvisionedDevice(ProvisionedIotDevice provisioned) {
        if (provisioned != null) {
            log.warn("Local IoT stub cleaning up thingName={}", provisioned.getAwsThingName());
        }
    }
}
