package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import jakarta.annotation.PreDestroy;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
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

@Component
@ConditionalOnProperty(
        name = "cazka.registry.aws-iot-control-plane-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AwsSdkIotControlPlaneAdapter implements AwsIotControlPlanePort {

    private static final Logger log = LoggerFactory.getLogger(AwsSdkIotControlPlaneAdapter.class);

    private final AwsIotProperties awsIotProperties;
    private final RegistryProperties registryProperties;
    private volatile IotClient iotClient;

    @Autowired
    public AwsSdkIotControlPlaneAdapter(
            AwsIotProperties awsIotProperties, RegistryProperties registryProperties) {
        this(awsIotProperties, registryProperties, null);
    }

    AwsSdkIotControlPlaneAdapter(
            AwsIotProperties awsIotProperties,
            RegistryProperties registryProperties,
            IotClient iotClient) {
        this.awsIotProperties = awsIotProperties;
        this.registryProperties = registryProperties;
        this.iotClient = iotClient;
    }

    @Override
    public ProvisionedIotDevice provisionDevice(UUID deviceId) {
        String thingName = registryProperties.getRegistry().getThingNamePrefix() + deviceId;
        String policyName = awsIotProperties.getDefaultPolicyName();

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

            // 2. Generate pasangan X.509 Certificate & Private Key aktif
            CreateKeysAndCertificateResponse certResponse =
                    client.createKeysAndCertificate(
                            CreateKeysAndCertificateRequest.builder().setAsActive(true).build());
            certificateId = certResponse.certificateId();
            certificateArn = certResponse.certificateArn();
            String certPem = certResponse.certificatePem();
            String privKey = certResponse.keyPair().privateKey();

            // 3. Ikat Policy dinamis & Thing ke sertifikat baru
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

            return new ProvisionedIotDevice(
                    thingName,
                    certificateId,
                    certificateArn,
                    policyName,
                    certPem,
                    privKey,
                    iotEndpoint);
        } catch (Exception ex) {
            log.error("AWS IoT Core provisioning failed for thing {}", thingName);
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
            log.error("AWS IoT Core certificate revocation failed");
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
                    "Compensating AWS IoT cleanup failed for thing {}; manual reconciliation required",
                    thingName);
        }
    }

    private void runBestEffort(Runnable action, String step, String thingName) {
        try {
            action.run();
        } catch (Exception ex) {
            log.warn("Best-effort AWS IoT cleanup step {} failed for thing {}", step, thingName);
        }
    }

    private String resolveIotEndpoint(IotClient client) {
        String configured = awsIotProperties.getBrokerEndpoint();
        if (configured != null && !configured.isBlank() && !configured.startsWith("localhost.")) {
            return configured;
        }
        return client.describeEndpoint(
                        DescribeEndpointRequest.builder().endpointType("iot:Data-ATS").build())
                .endpointAddress();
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
