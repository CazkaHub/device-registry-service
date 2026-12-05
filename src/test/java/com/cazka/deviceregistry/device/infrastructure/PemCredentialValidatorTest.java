package com.cazka.deviceregistry.device.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cazka.deviceregistry.device.infrastructure.PemCredentialValidator.ValidatedDeviceCredentials;
import com.cazka.deviceregistry.support.TestX509Support;
import com.cazka.deviceregistry.support.TestX509Support.EphemeralCertBundle;
import org.junit.jupiter.api.Test;

class PemCredentialValidatorTest {

    @Test
    void acceptsValidCertWithMatchingPkcs1RsaPrivateKeyAndNormalizesNewlines() {
        EphemeralCertBundle bundle =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-test", false);
        String crlfCert = bundle.getCertificatePem().replace("\n", "\r\n");
        String escapedKey = bundle.getPkcs1PrivateKeyPem().replace("\n", "\\n");

        ValidatedDeviceCredentials validated =
                PemCredentialValidator.normalizeAndValidateDeviceCredentials(crlfCert, escapedKey);

        assertThat(validated.getDeviceCertificatePem()).doesNotContain("\r");
        assertThat(validated.getDeviceCertificatePem()).endsWith("\n");
        assertThat(validated.getPrivateKeyPem()).doesNotContain("\\n");
        assertThat(validated.getPrivateKeyPem()).startsWith("-----BEGIN RSA PRIVATE KEY-----\n");
        assertThat(validated.getPrivateKeyPem()).endsWith("-----END RSA PRIVATE KEY-----\n");
    }

    @Test
    void acceptsValidCertWithMatchingPkcs8PrivateKey() {
        EphemeralCertBundle bundle =
                TestX509Support.generateSelfSignedRsa("cazka-esp32-test", false);

        ValidatedDeviceCredentials validated =
                PemCredentialValidator.normalizeAndValidateDeviceCredentials(
                        bundle.getCertificatePem(), bundle.getPkcs8PrivateKeyPem());

        assertThat(validated.getDeviceCertificatePem()).isEqualTo(bundle.getCertificatePem());
        assertThat(validated.getPrivateKeyPem()).isEqualTo(bundle.getPkcs8PrivateKeyPem());
    }

    @Test
    void rejectsMismatchedPrivateKeyForCertificate() {
        EphemeralCertBundle first = TestX509Support.generateSelfSignedRsa("device-a", false);
        EphemeralCertBundle second = TestX509Support.generateSelfSignedRsa("device-b", false);

        assertThatThrownBy(() ->
                        PemCredentialValidator.normalizeAndValidateDeviceCredentials(
                                first.getCertificatePem(), second.getPkcs1PrivateKeyPem()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void rejectsFakeStubPemCredentials() {
        String stubCert =
                "-----BEGIN CERTIFICATE-----\nLOCAL_DEV_STUB_CERTIFICATE_123\n-----END CERTIFICATE-----\n";
        String stubKey =
                "-----BEGIN RSA PRIVATE KEY-----\nLOCAL_DEV_STUB_PRIVATE_KEY_123\n-----END RSA PRIVATE KEY-----\n";

        assertThatThrownBy(() ->
                        PemCredentialValidator.normalizeAndValidateDeviceCredentials(
                                stubCert, stubKey))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsLeafCertificateAsRootCa() {
        EphemeralCertBundle leaf = TestX509Support.generateSelfSignedRsa("not-a-ca", false);

        assertThatThrownBy(() ->
                        PemCredentialValidator.normalizeAndValidateRootCaPem(
                                leaf.getCertificatePem()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("BasicConstraints");
    }
}
