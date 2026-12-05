package com.cazka.deviceregistry.config;

import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.device.infrastructure.PemCredentialValidator;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AwsIotRootCaProvider {

    private static final String DEFAULT_ROOT_CA_PATH = "classpath:certs/AmazonRootCA1.pem";

    @Autowired private AwsIotProperties awsIotProperties;
    @Autowired private ResourceLoader resourceLoader;

    private volatile CachedRootCa cachedRootCa;

    public String getRootCaPem() {
        String configuredPem = awsIotProperties.getRootCaPem();
        String configuredPath =
                awsIotProperties.getRootCaPath() != null
                                && !awsIotProperties.getRootCaPath().isBlank()
                        ? awsIotProperties.getRootCaPath().trim()
                        : DEFAULT_ROOT_CA_PATH;

        CachedRootCa current = this.cachedRootCa;
        if (current != null
                && Objects.equals(current.configuredPem, configuredPem)
                && Objects.equals(current.configuredPath, configuredPath)) {
            return current.validatedPem;
        }

        String resolved = resolveAndValidateRootCa(configuredPem, configuredPath);
        this.cachedRootCa = new CachedRootCa(configuredPem, configuredPath, resolved);
        return resolved;
    }

    private String resolveAndValidateRootCa(String configuredPem, String configuredPath) {
        if (configuredPem != null && !configuredPem.isBlank()) {
            try {
                return PemCredentialValidator.normalizeAndValidateRootCaPem(configuredPem);
            } catch (IllegalArgumentException ex) {
                log.warn(
                        "Configured aws.iot.root-ca-pem is not a valid X.509 CA certificate ({}); falling back to {}",
                        ex.getMessage(),
                        configuredPath);
            }
        }

        Resource resource = resourceLoader.getResource(configuredPath);
        if (!resource.exists()) {
            throw new AwsIotOperationException(
                    "ERR_AWS_IOT_PROVISIONING_FAILED",
                    "Root CA AWS IoT Core tidak ditemukan pada konfigurasi server");
        }
        try (InputStream in = resource.getInputStream()) {
            String rawPem = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return PemCredentialValidator.normalizeAndValidateRootCaPem(rawPem);
        } catch (IOException | IllegalArgumentException ex) {
            log.error("Failed to load valid AWS IoT Root CA from {}", configuredPath, ex);
            throw new AwsIotOperationException(
                    "ERR_AWS_IOT_PROVISIONING_FAILED",
                    "Gagal memuat Root CA AWS IoT Core yang valid");
        }
    }

    @AllArgsConstructor
    private static class CachedRootCa {

        private final String configuredPem;
        private final String configuredPath;
        private final String validatedPem;
    }
}
