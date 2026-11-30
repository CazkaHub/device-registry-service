package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development stub adapter when {@code cazka.registry.aws-iot-control-plane-enabled=false}.
 * Allows locker/device provisioning, replacement, and revocation testing without live AWS IAM
 * credentials. Production always uses {@link AwsSdkIotControlPlaneAdapter}.
 */
@Component
@ConditionalOnProperty(
        name = "cazka.registry.aws-iot-control-plane-enabled",
        havingValue = "false")
public class LocalStubIotControlPlaneAdapter implements AwsIotControlPlanePort {

    private static final Logger log =
            LoggerFactory.getLogger(LocalStubIotControlPlaneAdapter.class);

    private final AwsIotProperties awsIotProperties;
    private final RegistryProperties registryProperties;

    public LocalStubIotControlPlaneAdapter(
            AwsIotProperties awsIotProperties, RegistryProperties registryProperties) {
        this.awsIotProperties = awsIotProperties;
        this.registryProperties = registryProperties;
    }

    @Override
    public ProvisionedIotDevice provisionDevice(UUID deviceId) {
        String thingName = registryProperties.getRegistry().getThingNamePrefix() + deviceId;
        String certId = UUID.randomUUID().toString().replace("-", "");
        String certArn =
                "arn:aws:iot:"
                        + awsIotProperties.getRegion()
                        + ":000000000000:cert/"
                        + certId;
        String policyName = awsIotProperties.getDefaultPolicyName();

        log.warn("Local IoT stub provisioning device thingName={}", thingName);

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
