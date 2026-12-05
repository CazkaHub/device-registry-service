package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.PemCredentialValidator.ValidatedDeviceCredentials;
import jakarta.annotation.PreDestroy;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.iot.IotClient;
import software.amazon.awssdk.services.iot.model.AttachPolicyRequest;
import software.amazon.awssdk.services.iot.model.AttachThingPrincipalRequest;
import software.amazon.awssdk.services.iot.model.CertificateStatus;
import software.amazon.awssdk.services.iot.model.CreateKeysAndCertificateRequest;
import software.amazon.awssdk.services.iot.model.CreateKeysAndCertificateResponse;
import software.amazon.awssdk.services.iot.model.CreateThingRequest;
import software.amazon.awssdk.services.iot.model.DeleteCertificateRequest;
import software.amazon.awssdk.services.iot.model.DeleteThingRequest;
import software.amazon.awssdk.services.iot.model.DescribeEndpointRequest;
import software.amazon.awssdk.services.iot.model.DetachPolicyRequest;
import software.amazon.awssdk.services.iot.model.DetachThingPrincipalRequest;
import software.amazon.awssdk.services.iot.model.UpdateCertificateRequest;

@Slf4j
@Component
@ConditionalOnProperty(
        name = "cazka.registry.aws-iot-control-plane-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AwsSdkIotControlPlaneAdapter implements AwsIotControlPlanePort {

    private static final String DEFAULT_THING_NAME_PREFIX = "cazka-esp32-";

    @Autowired private AwsIotProperties awsIotProperties;
    @Autowired private RegistryProperties registryProperties;

    private volatile IotClient iotClient;

    @Override
    public ProvisionedIotDevice provisionDevice(UUID deviceId) {
        String configuredPrefix = registryProperties.getRegistry().getThingNamePrefix();
        String thingPrefix =
                configuredPrefix != null && !configuredPrefix.isBlank()
                        ? configuredPrefix.trim()
                        : DEFAULT_THING_NAME_PREFIX;
        String thingName = thingPrefix + deviceId;
        String policyName = resolvePolicyName();

        boolean thingCreated = false;
        boolean policyAttached = false;
        boolean principalAttached = false;
        String certificateId = null;
        String certificateArn = null;

        try {
            IotClient client = getOrCreateClient();
            // 1. Daftarkan identitas Thing di AWS IoT Core
            client.createThing(CreateThingRequest.builder().thingName(thingName).build());
            thingCreated = true;

            // 2. Generate pasangan X.509 Certificate & Private Key aktif per perangkat
            CreateKeysAndCertificateResponse certResponse =
                    client.createKeysAndCertificate(
                            CreateKeysAndCertificateRequest.builder().setAsActive(true).build());
            if (certResponse == null
                    || certResponse.certificateId() == null
                    || certResponse.certificateId().isBlank()
                    || certResponse.certificateArn() == null
                    || certResponse.certificateArn().isBlank()
                    || certResponse.keyPair() == null) {
                throw new IllegalStateException(
                        "AWS IoT Core returned an incomplete certificate/key response");
            }
            certificateId = certResponse.certificateId();
            certificateArn = certResponse.certificateArn();

            ValidatedDeviceCredentials validatedCredentials =
                    PemCredentialValidator.normalizeAndValidateDeviceCredentials(
                            certResponse.certificatePem(), certResponse.keyPair().privateKey());

            // 3. Ikat Policy & Thing ke sertifikat baru
            client.attachPolicy(
                    AttachPolicyRequest.builder()
                            .policyName(policyName)
                            .target(certificateArn)
                            .build());
            policyAttached = true;

            client.attachThingPrincipal(
                    AttachThingPrincipalRequest.builder()
                            .thingName(thingName)
                            .principal(certificateArn)
                            .build());
            principalAttached = true;

            String iotEndpoint = resolveIotEndpoint(client);

            log.info(
                    "Provisioned AWS IoT Core device thingName={} policyName={} iotEndpoint={}",
                    thingName,
                    policyName,
                    iotEndpoint);

            return ProvisionedIotDevice.builder()
                    .awsThingName(thingName)
                    .awsCertificateId(certificateId)
                    .awsCertificateArn(certificateArn)
                    .awsIotPolicyName(policyName)
                    .deviceCertificatePem(validatedCredentials.getDeviceCertificatePem())
                    .privateKeyPem(validatedCredentials.getPrivateKeyPem())
                    .iotEndpoint(iotEndpoint)
                    .build();
        } catch (Exception ex) {
            log.error(
                    "AWS IoT Core provisioning failed for thing={} policy={} reason={}",
                    thingName,
                    policyName,
                    describeError(ex),
                    ex);
            cleanupPartialProvision(
                    thingName,
                    policyName,
                    certificateId,
                    certificateArn,
                    thingCreated,
                    policyAttached,
                    principalAttached);
            throw new AwsIotOperationException(
                    "ERR_AWS_IOT_PROVISIONING_FAILED",
                    "Gagal melakukan provisioning perangkat di AWS IoT Core");
        }
    }

    @Override
    public void revokeCertificate(String awsCertificateId) {
        try {
            IotClient client = getOrCreateClient();
            client.updateCertificate(
                    UpdateCertificateRequest.builder()
                            .certificateId(awsCertificateId)
                            .newStatus(CertificateStatus.REVOKED)
                            .build());
        } catch (Exception ex) {
            log.error(
                    "AWS IoT Core certificate revocation failed reason={}", describeError(ex), ex);
            throw new AwsIotOperationException(
                    "ERR_AWS_IOT_SYNC_FAILED",
                    "Gagal mencabut sertifikat perangkat di AWS IoT Core");
        }
    }

    @Override
    public void cleanupProvisionedDevice(ProvisionedIotDevice provisioned) {
        if (provisioned == null) {
            return;
        }
        cleanupPartialProvision(
                provisioned.getAwsThingName(),
                provisioned.getAwsIotPolicyName(),
                provisioned.getAwsCertificateId(),
                provisioned.getAwsCertificateArn(),
                true,
                true,
                true);
    }

    @PreDestroy
    public void closeClient() {
        IotClient client = this.iotClient;
        if (client != null) {
            client.close();
            this.iotClient = null;
        }
    }

    private void cleanupPartialProvision(
            String thingName,
            String policyName,
            String certificateId,
            String certificateArn,
            boolean thingCreated,
            boolean policyAttached,
            boolean principalAttached) {
        if (!thingCreated && certificateId == null) {
            return;
        }
        try {
            IotClient client = getOrCreateClient();
            if (principalAttached && certificateArn != null) {
                runBestEffort(
                        () ->
                                client.detachThingPrincipal(
                                        DetachThingPrincipalRequest.builder()
                                                .thingName(thingName)
                                                .principal(certificateArn)
                                                .build()),
                        "detachThingPrincipal",
                        thingName);
            }
            if (policyAttached && certificateArn != null) {
                runBestEffort(
                        () ->
                                client.detachPolicy(
                                        DetachPolicyRequest.builder()
                                                .policyName(policyName)
                                                .target(certificateArn)
                                                .build()),
                        "detachPolicy",
                        thingName);
            }
            if (certificateId != null) {
                runBestEffort(
                        () ->
                                client.updateCertificate(
                                        UpdateCertificateRequest.builder()
                                                .certificateId(certificateId)
                                                .newStatus(CertificateStatus.REVOKED)
                                                .build()),
                        "revokeCertificate",
                        thingName);
                runBestEffort(
                        () ->
                                client.deleteCertificate(
                                        DeleteCertificateRequest.builder()
                                                .certificateId(certificateId)
                                                .forceDelete(true)
                                                .build()),
                        "deleteCertificate",
                        thingName);
            }
            if (thingCreated) {
                runBestEffort(
                        () ->
                                client.deleteThing(
                                        DeleteThingRequest.builder().thingName(thingName).build()),
                        "deleteThing",
                        thingName);
            }
        } catch (Exception ex) {
            log.error(
                    "Compensating AWS IoT cleanup failed for thing={} reason={}; manual reconciliation required",
                    thingName,
                    describeError(ex),
                    ex);
        }
    }

    private void runBestEffort(Runnable action, String step, String thingName) {
        try {
            action.run();
        } catch (Exception ex) {
            log.warn(
                    "Best-effort AWS IoT cleanup step={} failed for thing={} reason={}",
                    step,
                    thingName,
                    describeError(ex));
        }
    }

    private String resolvePolicyName() {
        String configuredPolicy = awsIotProperties.getDefaultPolicyName();
        if (configuredPolicy != null
                && !configuredPolicy.isBlank()
                && !AwsIotProperties.DEVICE_POLICY_NAME.equals(configuredPolicy.trim())) {
            log.warn(
                    "Ignoring configured aws.iot.default-policy-name='{}'; enforcing '{}'",
                    configuredPolicy.trim(),
                    AwsIotProperties.DEVICE_POLICY_NAME);
        }
        return AwsIotProperties.DEVICE_POLICY_NAME;
    }

    private String resolveIotEndpoint(IotClient client) {
        String normalizedConfigured = normalizeEndpointHost(awsIotProperties.getBrokerEndpoint());
        if (isUsableConfiguredEndpoint(normalizedConfigured)) {
            return normalizedConfigured;
        }
        String resolved =
                normalizeEndpointHost(
                        client.describeEndpoint(
                                        DescribeEndpointRequest.builder()
                                                .endpointType("iot:Data-ATS")
                                                .build())
                                .endpointAddress());
        if (resolved.isBlank()) {
            throw new IllegalStateException("AWS IoT Core returned an empty Data-ATS endpoint");
        }
        return resolved;
    }

    private static String normalizeEndpointHost(String rawEndpoint) {
        if (rawEndpoint == null) {
            return "";
        }
        String cleaned = rawEndpoint.trim();
        int schemeIdx = cleaned.indexOf("://");
        if (schemeIdx >= 0) {
            cleaned = cleaned.substring(schemeIdx + 3);
        }
        int slashIdx = cleaned.indexOf('/');
        if (slashIdx >= 0) {
            cleaned = cleaned.substring(0, slashIdx);
        }
        int portIdx = cleaned.indexOf(':');
        if (portIdx >= 0) {
            cleaned = cleaned.substring(0, portIdx);
        }
        return cleaned.trim();
    }

    private static boolean isUsableConfiguredEndpoint(String endpointHost) {
        return !endpointHost.isBlank()
                && !endpointHost.equalsIgnoreCase("localhost")
                && !endpointHost.toLowerCase().startsWith("localhost.")
                && !endpointHost.equals("127.0.0.1");
    }

    private static String describeError(Exception ex) {
        if (ex instanceof AwsServiceException awsEx && awsEx.awsErrorDetails() != null) {
            return awsEx.awsErrorDetails().errorCode()
                    + " (HTTP "
                    + awsEx.statusCode()
                    + "): "
                    + awsEx.awsErrorDetails().errorMessage();
        }
        return ex.getClass().getSimpleName() + ": " + ex.getMessage();
    }

    private IotClient getOrCreateClient() {
        if (iotClient == null) {
            synchronized (this) {
                if (iotClient == null) {
                    iotClient =
                            IotClient.builder()
                                    .region(Region.of(awsIotProperties.getRegion()))
                                    .build();
                }
            }
        }
        return iotClient;
    }
}
