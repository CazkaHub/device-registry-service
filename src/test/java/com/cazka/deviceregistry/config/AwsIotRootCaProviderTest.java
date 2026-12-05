package com.cazka.deviceregistry.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.cazka.deviceregistry.device.infrastructure.PemCredentialValidator;
import com.cazka.deviceregistry.support.TestX509Support;
import com.cazka.deviceregistry.support.TestX509Support.EphemeralCertBundle;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.test.util.ReflectionTestUtils;

class AwsIotRootCaProviderTest {

    private static final String AMAZON_ROOT_CA_1_SHA256 =
            "8ecde6884f3d87b1125ba31ac3fcb13d7016de7f57cc904fe1cb97c6ae98196e";

    @Test
    void loadsBundledAmazonRootCa1WhenRootCaPemPropertyIsBlank() throws Exception {
        AwsIotProperties props = new AwsIotProperties();
        AwsIotRootCaProvider provider = createProvider(props);

        String rootCaPem = provider.getRootCaPem();
        X509Certificate cert = PemCredentialValidator.parseAndValidateX509Certificate(rootCaPem);

        assertThat(cert.getSubjectX500Principal().getName())
                .contains("CN=Amazon Root CA 1")
                .contains("O=Amazon");
        assertThat(cert.getBasicConstraints()).isGreaterThanOrEqualTo(0);

        byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
        assertThat(HexFormat.of().formatHex(sha256)).isEqualTo(AMAZON_ROOT_CA_1_SHA256);
    }

    @Test
    void fallsBackToBundledAmazonRootCa1WhenConfiguredRootCaPemIsPlaceholder() throws Exception {
        AwsIotProperties props = new AwsIotProperties();
        props.setRootCaPem(
                "-----BEGIN CERTIFICATE-----\nTEST_AMAZON_ROOT_CA_1\n-----END CERTIFICATE-----");
        AwsIotRootCaProvider provider = createProvider(props);

        String rootCaPem = provider.getRootCaPem();
        X509Certificate cert = PemCredentialValidator.parseAndValidateX509Certificate(rootCaPem);

        byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
        assertThat(HexFormat.of().formatHex(sha256)).isEqualTo(AMAZON_ROOT_CA_1_SHA256);
    }

    @Test
    void usesValidConfiguredRootCaPemOverrideWithNormalizedNewlines() throws Exception {
        EphemeralCertBundle customCa =
                TestX509Support.generateSelfSignedRsa("Custom Test Root CA", true);
        AwsIotProperties props = new AwsIotProperties();
        props.setRootCaPem(customCa.getCertificatePem().replace("\n", "\\n"));
        AwsIotRootCaProvider provider = createProvider(props);

        String rootCaPem = provider.getRootCaPem();
        X509Certificate cert = PemCredentialValidator.parseAndValidateX509Certificate(rootCaPem);

        assertThat(rootCaPem).doesNotContain("\\n");
        assertThat(cert.getSubjectX500Principal().getName()).contains("CN=Custom Test Root CA");
    }

    private AwsIotRootCaProvider createProvider(AwsIotProperties properties) {
        AwsIotRootCaProvider provider = new AwsIotRootCaProvider();
        ReflectionTestUtils.setField(provider, "awsIotProperties", properties);
        ReflectionTestUtils.setField(provider, "resourceLoader", new DefaultResourceLoader());
        return provider;
    }
}
