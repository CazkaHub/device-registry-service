package com.cazka.deviceregistry.device.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.support.TestX509Support;
import com.cazka.deviceregistry.support.TestX509Support.EphemeralCertBundle;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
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
import software.amazon.awssdk.services.iot.model.DescribeEndpointResponse;
import software.amazon.awssdk.services.iot.model.KeyPair;
import software.amazon.awssdk.services.iot.model.UpdateCertificateRequest;

class AwsSdkIotControlPlaneAdapterTest {

    @Test
    void provisionDeviceCreatesThingCertificateAttachesPolicyAndThingPrincipal() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setBrokerEndpoint("abc123-ats.iot.ap-southeast-1.amazonaws.com");
        RegistryProperties registryProperties = new RegistryProperties();

        UUID deviceUuid = UUID.randomUUID();
        String expectedThingName = "cazka-esp32-" + deviceUuid;
        String certId = "cert-id-123";
        String certArn = "arn:aws:iot:ap-southeast-1:123456789012:cert/" + certId;
        EphemeralCertBundle generated =
                TestX509Support.generateSelfSignedRsa(expectedThingName, false);
        String certPem = generated.getCertificatePem();
        String privKey = generated.getPkcs1PrivateKeyPem();

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId(certId)
                                .certificateArn(certArn)
                                .certificatePem(certPem)
                                .keyPair(KeyPair.builder().privateKey(privKey).build())
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        ProvisionedIotDevice result = adapter.provisionDevice(deviceUuid);

        ArgumentCaptor<CreateThingRequest> thingCaptor =
                ArgumentCaptor.forClass(CreateThingRequest.class);
        verify(iotClient).createThing(thingCaptor.capture());
        assertThat(thingCaptor.getValue().thingName()).isEqualTo(expectedThingName);

        ArgumentCaptor<CreateKeysAndCertificateRequest> certCaptor =
                ArgumentCaptor.forClass(CreateKeysAndCertificateRequest.class);
        verify(iotClient).createKeysAndCertificate(certCaptor.capture());
        assertThat(certCaptor.getValue().setAsActive()).isTrue();

        ArgumentCaptor<AttachPolicyRequest> policyCaptor =
                ArgumentCaptor.forClass(AttachPolicyRequest.class);
        verify(iotClient).attachPolicy(policyCaptor.capture());
        assertThat(policyCaptor.getValue().policyName()).isEqualTo("ChargeLocker-Device-Policy");
        assertThat(policyCaptor.getValue().target()).isEqualTo(certArn);

        ArgumentCaptor<AttachThingPrincipalRequest> principalCaptor =
                ArgumentCaptor.forClass(AttachThingPrincipalRequest.class);
        verify(iotClient).attachThingPrincipal(principalCaptor.capture());
        assertThat(principalCaptor.getValue().thingName()).isEqualTo(expectedThingName);
        assertThat(principalCaptor.getValue().principal()).isEqualTo(certArn);

        verify(iotClient, never()).describeEndpoint(any(DescribeEndpointRequest.class));

        assertThat(result.getAwsThingName()).isEqualTo(expectedThingName);
        assertThat(result.getAwsCertificateId()).isEqualTo(certId);
        assertThat(result.getAwsCertificateArn()).isEqualTo(certArn);
        assertThat(result.getAwsIotPolicyName()).isEqualTo("ChargeLocker-Device-Policy");
        assertThat(result.getDeviceCertificatePem()).isEqualTo(certPem);
        assertThat(result.getPrivateKeyPem()).isEqualTo(privKey);
        assertThat(result.getIotEndpoint())
                .isEqualTo("abc123-ats.iot.ap-southeast-1.amazonaws.com");
    }

    @Test
    void provisionDeviceResolvesDataAtsEndpointWhenConfiguredEndpointIsPlaceholder() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        RegistryProperties registryProperties = new RegistryProperties();
        EphemeralCertBundle generated =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-endpoint", false);

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId("cert-1")
                                .certificateArn("arn:aws:iot:ap-southeast-1:123456789012:cert/1")
                                .certificatePem(generated.getCertificatePem())
                                .keyPair(
                                        KeyPair.builder()
                                                .privateKey(generated.getPkcs1PrivateKeyPem())
                                                .build())
                                .build());
        when(iotClient.describeEndpoint(any(DescribeEndpointRequest.class)))
                .thenReturn(
                        DescribeEndpointResponse.builder()
                                .endpointAddress("resolved-ats.iot.ap-southeast-1.amazonaws.com")
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        ProvisionedIotDevice result = adapter.provisionDevice(UUID.randomUUID());

        ArgumentCaptor<DescribeEndpointRequest> endpointCaptor =
                ArgumentCaptor.forClass(DescribeEndpointRequest.class);
        verify(iotClient).describeEndpoint(endpointCaptor.capture());
        assertThat(endpointCaptor.getValue().endpointType()).isEqualTo("iot:Data-ATS");
        assertThat(result.getIotEndpoint())
                .isEqualTo("resolved-ats.iot.ap-southeast-1.amazonaws.com");
    }

    @Test
    void provisionDeviceNormalizesConfiguredBrokerEndpointWithSchemeAndPort() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setBrokerEndpoint(
                "mqtts://abc123-ats.iot.ap-southeast-1.amazonaws.com:8883/");
        RegistryProperties registryProperties = new RegistryProperties();
        EphemeralCertBundle generated =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-scheme", false);

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId("cert-2")
                                .certificateArn("arn:aws:iot:ap-southeast-1:123456789012:cert/2")
                                .certificatePem(generated.getCertificatePem())
                                .keyPair(
                                        KeyPair.builder()
                                                .privateKey(generated.getPkcs1PrivateKeyPem())
                                                .build())
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        ProvisionedIotDevice result = adapter.provisionDevice(UUID.randomUUID());

        assertThat(result.getIotEndpoint())
                .isEqualTo("abc123-ats.iot.ap-southeast-1.amazonaws.com");
    }

    @Test
    void provisionDeviceCleansUpWhenReturnedCredentialsFailCryptographicValidation() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setBrokerEndpoint("abc123-ats.iot.ap-southeast-1.amazonaws.com");
        RegistryProperties registryProperties = new RegistryProperties();

        EphemeralCertBundle certBundle =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-cert", false);
        EphemeralCertBundle mismatchedKeyBundle =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-other", false);

        UUID deviceUuid = UUID.randomUUID();
        String expectedThingName = "cazka-esp32-" + deviceUuid;
        String certId = "cert-bad-1";

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId(certId)
                                .certificateArn(
                                        "arn:aws:iot:ap-southeast-1:123456789012:cert/" + certId)
                                .certificatePem(certBundle.getCertificatePem())
                                .keyPair(
                                        KeyPair.builder()
                                                .privateKey(
                                                        mismatchedKeyBundle.getPkcs1PrivateKeyPem())
                                                .build())
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        assertThatThrownBy(() -> adapter.provisionDevice(deviceUuid))
                .isInstanceOf(AwsIotOperationException.class);

        verify(iotClient, never()).attachPolicy(any(AttachPolicyRequest.class));
        verify(iotClient, never()).attachThingPrincipal(any(AttachThingPrincipalRequest.class));

        ArgumentCaptor<UpdateCertificateRequest> revokeCaptor =
                ArgumentCaptor.forClass(UpdateCertificateRequest.class);
        verify(iotClient).updateCertificate(revokeCaptor.capture());
        assertThat(revokeCaptor.getValue().certificateId()).isEqualTo(certId);
        assertThat(revokeCaptor.getValue().newStatus()).isEqualTo(CertificateStatus.REVOKED);

        ArgumentCaptor<DeleteCertificateRequest> deleteCertCaptor =
                ArgumentCaptor.forClass(DeleteCertificateRequest.class);
        verify(iotClient).deleteCertificate(deleteCertCaptor.capture());
        assertThat(deleteCertCaptor.getValue().certificateId()).isEqualTo(certId);
        assertThat(deleteCertCaptor.getValue().forceDelete()).isTrue();

        ArgumentCaptor<DeleteThingRequest> deleteThingCaptor =
                ArgumentCaptor.forClass(DeleteThingRequest.class);
        verify(iotClient).deleteThing(deleteThingCaptor.capture());
        assertThat(deleteThingCaptor.getValue().thingName()).isEqualTo(expectedThingName);
    }

    @Test
    void provisionDeviceEnforcesChargeLockerDevicePolicyEvenWhenConfiguredPolicyDiffers() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setBrokerEndpoint("abc123-ats.iot.ap-southeast-1.amazonaws.com");
        awsIotProperties.setDefaultPolicyName("ChargeLockerDeviceStrictPolicy");
        RegistryProperties registryProperties = new RegistryProperties();

        EphemeralCertBundle generated =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-policy-override", false);
        String certArn = "arn:aws:iot:ap-southeast-1:123456789012:cert/cert-override";

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId("cert-override")
                                .certificateArn(certArn)
                                .certificatePem(generated.getCertificatePem())
                                .keyPair(
                                        KeyPair.builder()
                                                .privateKey(generated.getPkcs1PrivateKeyPem())
                                                .build())
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        ProvisionedIotDevice result = adapter.provisionDevice(UUID.randomUUID());

        ArgumentCaptor<AttachPolicyRequest> policyCaptor =
                ArgumentCaptor.forClass(AttachPolicyRequest.class);
        verify(iotClient).attachPolicy(policyCaptor.capture());
        assertThat(policyCaptor.getValue().policyName()).isEqualTo("ChargeLocker-Device-Policy");
        assertThat(policyCaptor.getValue().target()).isEqualTo(certArn);
        assertThat(result.getAwsIotPolicyName()).isEqualTo("ChargeLocker-Device-Policy");
    }

    @Test
    void provisionDeviceEnforcesChargeLockerDevicePolicyWhenConfiguredPolicyIsBlank() {
        IotClient iotClient = mock(IotClient.class);
        AwsIotProperties awsIotProperties = new AwsIotProperties();
        awsIotProperties.setBrokerEndpoint("abc123-ats.iot.ap-southeast-1.amazonaws.com");
        awsIotProperties.setDefaultPolicyName("   ");
        RegistryProperties registryProperties = new RegistryProperties();

        EphemeralCertBundle generated =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-policy-blank", false);
        String certArn = "arn:aws:iot:ap-southeast-1:123456789012:cert/cert-blank";

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId("cert-blank")
                                .certificateArn(certArn)
                                .certificatePem(generated.getCertificatePem())
                                .keyPair(
                                        KeyPair.builder()
                                                .privateKey(generated.getPkcs1PrivateKeyPem())
                                                .build())
                                .build());

        AwsSdkIotControlPlaneAdapter adapter =
                createAdapter(awsIotProperties, registryProperties, iotClient);

        ProvisionedIotDevice result = adapter.provisionDevice(UUID.randomUUID());

        ArgumentCaptor<AttachPolicyRequest> policyCaptor =
                ArgumentCaptor.forClass(AttachPolicyRequest.class);
        verify(iotClient).attachPolicy(policyCaptor.capture());
        assertThat(policyCaptor.getValue().policyName()).isEqualTo("ChargeLocker-Device-Policy");
        assertThat(result.getAwsIotPolicyName()).isEqualTo("ChargeLocker-Device-Policy");
    }

    private AwsSdkIotControlPlaneAdapter createAdapter(
            AwsIotProperties awsIotProperties,
            RegistryProperties registryProperties,
            IotClient iotClient) {
        AwsSdkIotControlPlaneAdapter adapter = new AwsSdkIotControlPlaneAdapter();
        ReflectionTestUtils.setField(adapter, "awsIotProperties", awsIotProperties);
        ReflectionTestUtils.setField(adapter, "registryProperties", registryProperties);
        ReflectionTestUtils.setField(adapter, "iotClient", iotClient);
        return adapter;
    }
}
