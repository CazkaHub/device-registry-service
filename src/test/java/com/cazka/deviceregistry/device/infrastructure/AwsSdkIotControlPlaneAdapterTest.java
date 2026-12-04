package com.cazka.deviceregistry.device.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.iot.IotClient;
import software.amazon.awssdk.services.iot.model.AttachPolicyRequest;
import software.amazon.awssdk.services.iot.model.AttachThingPrincipalRequest;
import software.amazon.awssdk.services.iot.model.CreateKeysAndCertificateRequest;
import software.amazon.awssdk.services.iot.model.CreateKeysAndCertificateResponse;
import software.amazon.awssdk.services.iot.model.CreateThingRequest;
import software.amazon.awssdk.services.iot.model.DescribeEndpointRequest;
import software.amazon.awssdk.services.iot.model.DescribeEndpointResponse;
import software.amazon.awssdk.services.iot.model.KeyPair;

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
        String certPem = "-----BEGIN CERTIFICATE-----\nCERT\n-----END CERTIFICATE-----";
        String privKey = "-----BEGIN RSA PRIVATE KEY-----\nKEY\n-----END RSA PRIVATE KEY-----";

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

        when(iotClient.createKeysAndCertificate(any(CreateKeysAndCertificateRequest.class)))
                .thenReturn(
                        CreateKeysAndCertificateResponse.builder()
                                .certificateId("cert-1")
                                .certificateArn("arn:aws:iot:ap-southeast-1:123456789012:cert/1")
                                .certificatePem("CERT")
                                .keyPair(KeyPair.builder().privateKey("PRIV").build())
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
