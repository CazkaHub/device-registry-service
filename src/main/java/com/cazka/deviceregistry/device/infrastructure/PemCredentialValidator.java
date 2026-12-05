package com.cazka.deviceregistry.device.infrastructure;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import lombok.AllArgsConstructor;
import lombok.Getter;

public final class PemCredentialValidator {

    private static final String BEGIN_CERTIFICATE = "-----BEGIN CERTIFICATE-----";
    private static final String END_CERTIFICATE = "-----END CERTIFICATE-----";
    private static final String BEGIN_RSA_PRIVATE_KEY = "-----BEGIN RSA PRIVATE KEY-----";
    private static final String END_RSA_PRIVATE_KEY = "-----END RSA PRIVATE KEY-----";
    private static final String BEGIN_PKCS8_PRIVATE_KEY = "-----BEGIN PRIVATE KEY-----";
    private static final String END_PKCS8_PRIVATE_KEY = "-----END PRIVATE KEY-----";

    private static final byte[] PKCS8_VERSION_ZERO = new byte[] {0x02, 0x01, 0x00};
    private static final byte[] PKCS8_RSA_ALGORITHM_IDENTIFIER =
            new byte[] {
                0x30,
                0x0D,
                0x06,
                0x09,
                0x2A,
                (byte) 0x86,
                0x48,
                (byte) 0x86,
                (byte) 0xF7,
                0x0D,
                0x01,
                0x01,
                0x01,
                0x05,
                0x00
            };
    private static final byte[] KEY_PAIR_PROBE =
            "cazka-aws-iot-credential-validation".getBytes(StandardCharsets.UTF_8);

    private PemCredentialValidator() {}

    public static String normalizePem(String rawPem) {
        if (rawPem == null || rawPem.isBlank()) {
            throw new IllegalArgumentException("PEM content must not be blank");
        }
        String normalized =
                rawPem.replace("\\r\\n", "\n")
                        .replace("\\n", "\n")
                        .replace("\r\n", "\n")
                        .replace("\r", "\n")
                        .trim();
        return normalized + "\n";
    }

    public static String normalizeAndValidateRootCaPem(String rawPem) {
        String normalized = normalizePem(rawPem);
        X509Certificate cert = parseAndValidateX509Certificate(normalized);
        if (cert.getBasicConstraints() < 0) {
            throw new IllegalArgumentException(
                    "Root CA certificate is missing CA BasicConstraints");
        }
        return normalized;
    }

    public static ValidatedDeviceCredentials normalizeAndValidateDeviceCredentials(
            String rawCertificatePem, String rawPrivateKeyPem) {
        String normalizedCert = normalizePem(rawCertificatePem);
        String normalizedKey = normalizePem(rawPrivateKeyPem);

        X509Certificate certificate = parseAndValidateX509Certificate(normalizedCert);
        PrivateKey privateKey = parsePrivateKey(normalizedKey);
        verifyKeyPairMatches(certificate, privateKey);

        return new ValidatedDeviceCredentials(normalizedCert, normalizedKey);
    }

    public static X509Certificate parseAndValidateX509Certificate(String normalizedPem) {
        if (!normalizedPem.contains(BEGIN_CERTIFICATE)
                || !normalizedPem.contains(END_CERTIFICATE)) {
            throw new IllegalArgumentException("Invalid X.509 certificate PEM boundaries");
        }
        try {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            Certificate cert =
                    factory.generateCertificate(
                            new ByteArrayInputStream(
                                    normalizedPem.getBytes(StandardCharsets.UTF_8)));
            if (!(cert instanceof X509Certificate x509)) {
                throw new IllegalArgumentException("Parsed certificate is not X.509");
            }
            x509.checkValidity();
            return x509;
        } catch (GeneralSecurityException ex) {
            throw new IllegalArgumentException("Failed to validate X.509 certificate PEM", ex);
        }
    }

    public static PrivateKey parsePrivateKey(String normalizedPem) {
        if (normalizedPem.contains(BEGIN_RSA_PRIVATE_KEY)
                && normalizedPem.contains(END_RSA_PRIVATE_KEY)) {
            byte[] pkcs1Der =
                    extractPemDer(normalizedPem, BEGIN_RSA_PRIVATE_KEY, END_RSA_PRIVATE_KEY);
            byte[] pkcs8Der = wrapPkcs1InPkcs8(pkcs1Der);
            try {
                return KeyFactory.getInstance("RSA")
                        .generatePrivate(new PKCS8EncodedKeySpec(pkcs8Der));
            } catch (GeneralSecurityException ex) {
                throw new IllegalArgumentException(
                        "Failed to parse PKCS#1 RSA private key PEM", ex);
            }
        }
        if (normalizedPem.contains(BEGIN_PKCS8_PRIVATE_KEY)
                && normalizedPem.contains(END_PKCS8_PRIVATE_KEY)) {
            byte[] pkcs8Der =
                    extractPemDer(normalizedPem, BEGIN_PKCS8_PRIVATE_KEY, END_PKCS8_PRIVATE_KEY);
            PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(pkcs8Der);
            try {
                return KeyFactory.getInstance("RSA").generatePrivate(keySpec);
            } catch (InvalidKeySpecException rsaEx) {
                try {
                    return KeyFactory.getInstance("EC").generatePrivate(keySpec);
                } catch (GeneralSecurityException ecEx) {
                    throw new IllegalArgumentException(
                            "Failed to parse PKCS#8 private key PEM", ecEx);
                }
            } catch (GeneralSecurityException ex) {
                throw new IllegalArgumentException("Failed to parse PKCS#8 private key PEM", ex);
            }
        }
        throw new IllegalArgumentException(
                "Private key PEM must be an unencrypted PKCS#1 RSA or PKCS#8 private key");
    }

    private static void verifyKeyPairMatches(X509Certificate certificate, PrivateKey privateKey) {
        String keyAlgorithm = privateKey.getAlgorithm();
        String sigAlgorithm;
        if ("RSA".equalsIgnoreCase(keyAlgorithm)) {
            sigAlgorithm = "SHA256withRSA";
        } else if ("EC".equalsIgnoreCase(keyAlgorithm)) {
            sigAlgorithm = "SHA256withECDSA";
        } else {
            throw new IllegalArgumentException(
                    "Unsupported private key algorithm: " + keyAlgorithm);
        }

        try {
            Signature signer = Signature.getInstance(sigAlgorithm);
            signer.initSign(privateKey);
            signer.update(KEY_PAIR_PROBE);
            byte[] signatureBytes = signer.sign();

            Signature verifier = Signature.getInstance(sigAlgorithm);
            verifier.initVerify(certificate.getPublicKey());
            verifier.update(KEY_PAIR_PROBE);
            if (!verifier.verify(signatureBytes)) {
                throw new IllegalArgumentException(
                        "Device private key does not match device certificate public key");
            }
        } catch (GeneralSecurityException ex) {
            throw new IllegalArgumentException(
                    "Device private key could not be verified against device certificate", ex);
        }
    }

    private static byte[] extractPemDer(
            String normalizedPem, String beginMarker, String endMarker) {
        int start = normalizedPem.indexOf(beginMarker);
        int end = normalizedPem.indexOf(endMarker, start + beginMarker.length());
        if (start < 0 || end < 0) {
            throw new IllegalArgumentException("Malformed PEM markers");
        }
        String base64Body =
                normalizedPem.substring(start + beginMarker.length(), end).replaceAll("\\s+", "");
        if (base64Body.isEmpty()) {
            throw new IllegalArgumentException("Empty PEM body");
        }
        try {
            return Base64.getDecoder().decode(base64Body);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("PEM body is not valid Base64", ex);
        }
    }

    private static byte[] wrapPkcs1InPkcs8(byte[] pkcs1Der) {
        byte[] octetLen = encodeDerLength(pkcs1Der.length);
        int innerLen =
                PKCS8_VERSION_ZERO.length
                        + PKCS8_RSA_ALGORITHM_IDENTIFIER.length
                        + 1
                        + octetLen.length
                        + pkcs1Der.length;
        byte[] seqLen = encodeDerLength(innerLen);

        ByteArrayOutputStream out = new ByteArrayOutputStream(1 + seqLen.length + innerLen);
        out.write(0x30);
        out.write(seqLen, 0, seqLen.length);
        out.write(PKCS8_VERSION_ZERO, 0, PKCS8_VERSION_ZERO.length);
        out.write(PKCS8_RSA_ALGORITHM_IDENTIFIER, 0, PKCS8_RSA_ALGORITHM_IDENTIFIER.length);
        out.write(0x04);
        out.write(octetLen, 0, octetLen.length);
        out.write(pkcs1Der, 0, pkcs1Der.length);
        return out.toByteArray();
    }

    private static byte[] encodeDerLength(int length) {
        if (length < 0x80) {
            return new byte[] {(byte) length};
        }
        if (length < 0x100) {
            return new byte[] {(byte) 0x81, (byte) length};
        }
        if (length < 0x10000) {
            return new byte[] {(byte) 0x82, (byte) (length >> 8), (byte) length};
        }
        return new byte[] {(byte) 0x83, (byte) (length >> 16), (byte) (length >> 8), (byte) length};
    }

    @Getter
    @AllArgsConstructor
    public static class ValidatedDeviceCredentials {

        private final String deviceCertificatePem;
        private final String privateKeyPem;
    }
}
