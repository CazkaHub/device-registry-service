package com.cazka.deviceregistry.support;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.RSAPrivateCrtKey;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import lombok.AllArgsConstructor;
import lombok.Getter;

public final class TestX509Support {

    private static final DateTimeFormatter UTC_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyMMddHHmmss'Z'").withZone(ZoneOffset.UTC);

    private static final byte[] SHA256_WITH_RSA_ALG_ID =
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
                0x0B,
                0x05,
                0x00
            };

    private static final byte[] OID_COMMON_NAME = new byte[] {0x06, 0x03, 0x55, 0x04, 0x03};
    private static final byte[] BASIC_CONSTRAINTS_CA_EXTENSION =
            new byte[] {
                0x30,
                0x0F,
                0x06,
                0x03,
                0x55,
                0x1D,
                0x13,
                0x01,
                0x01,
                (byte) 0xFF,
                0x04,
                0x05,
                0x30,
                0x03,
                0x01,
                0x01,
                (byte) 0xFF
            };

    private TestX509Support() {}

    public static EphemeralCertBundle generateSelfSignedRsa(String commonName, boolean isCa) {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            KeyPair keyPair = kpg.generateKeyPair();

            byte[] tbsCert = buildTbsCertificate(commonName, keyPair, isCa);

            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(keyPair.getPrivate());
            signer.update(tbsCert);
            byte[] signatureBytes = signer.sign();

            ByteArrayOutputStream certBody = new ByteArrayOutputStream();
            certBody.write(tbsCert);
            certBody.write(SHA256_WITH_RSA_ALG_ID);
            certBody.write(derBitString(signatureBytes));
            byte[] certDer = derSequence(certBody.toByteArray());

            String certPem = toPem("CERTIFICATE", certDer);
            String pkcs1Pem =
                    toPem("RSA PRIVATE KEY", toPkcs1Der((RSAPrivateCrtKey) keyPair.getPrivate()));
            String pkcs8Pem = toPem("PRIVATE KEY", keyPair.getPrivate().getEncoded());

            return new EphemeralCertBundle(certPem, pkcs1Pem, pkcs8Pem);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate ephemeral test X.509 bundle", ex);
        }
    }

    private static byte[] buildTbsCertificate(String commonName, KeyPair keyPair, boolean isCa)
            throws Exception {
        ByteArrayOutputStream tbs = new ByteArrayOutputStream();
        // version [0] EXPLICIT INTEGER 2 (v3)
        tbs.write(derExplicit(0, derInteger(BigInteger.TWO)));
        // serialNumber
        tbs.write(derInteger(new BigInteger(64, new SecureRandom()).abs().add(BigInteger.ONE)));
        // signature algorithm
        tbs.write(SHA256_WITH_RSA_ALG_ID);
        // issuer & subject
        byte[] name = buildName(commonName);
        tbs.write(name);
        // validity (1 day ago -> 30 days ahead)
        Instant now = Instant.now();
        ByteArrayOutputStream validity = new ByteArrayOutputStream();
        validity.write(derUtcTime(now.minus(1, ChronoUnit.DAYS)));
        validity.write(derUtcTime(now.plus(30, ChronoUnit.DAYS)));
        tbs.write(derSequence(validity.toByteArray()));
        // subject
        tbs.write(name);
        // subjectPublicKeyInfo
        tbs.write(keyPair.getPublic().getEncoded());
        // extensions [3] EXPLICIT SEQUENCE { BasicConstraints CA=TRUE }
        if (isCa) {
            tbs.write(derExplicit(3, derSequence(BASIC_CONSTRAINTS_CA_EXTENSION)));
        }
        return derSequence(tbs.toByteArray());
    }

    private static byte[] buildName(String commonName) throws Exception {
        ByteArrayOutputStream atv = new ByteArrayOutputStream();
        atv.write(OID_COMMON_NAME);
        byte[] utf8 = commonName.getBytes(StandardCharsets.UTF_8);
        atv.write(derTag(0x0C, utf8));
        byte[] rdn = derTag(0x31, derSequence(atv.toByteArray()));
        return derSequence(rdn);
    }

    private static byte[] toPkcs1Der(RSAPrivateCrtKey key) throws Exception {
        ByteArrayOutputStream seq = new ByteArrayOutputStream();
        seq.write(derInteger(BigInteger.ZERO));
        seq.write(derInteger(key.getModulus()));
        seq.write(derInteger(key.getPublicExponent()));
        seq.write(derInteger(key.getPrivateExponent()));
        seq.write(derInteger(key.getPrimeP()));
        seq.write(derInteger(key.getPrimeQ()));
        seq.write(derInteger(key.getPrimeExponentP()));
        seq.write(derInteger(key.getPrimeExponentQ()));
        seq.write(derInteger(key.getCrtCoefficient()));
        return derSequence(seq.toByteArray());
    }

    private static byte[] derSequence(byte[] content) {
        return derTag(0x30, content);
    }

    private static byte[] derExplicit(int tagNumber, byte[] content) {
        return derTag(0xA0 | tagNumber, content);
    }

    private static byte[] derInteger(BigInteger value) {
        return derTag(0x02, value.toByteArray());
    }

    private static byte[] derUtcTime(Instant instant) {
        return derTag(0x17, UTC_TIME_FORMAT.format(instant).getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] derBitString(byte[] bytes) {
        byte[] content = new byte[bytes.length + 1];
        content[0] = 0x00;
        System.arraycopy(bytes, 0, content, 1, bytes.length);
        return derTag(0x03, content);
    }

    private static byte[] derTag(int tag, byte[] content) {
        byte[] lenBytes = derLength(content.length);
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 + lenBytes.length + content.length);
        out.write(tag);
        out.write(lenBytes, 0, lenBytes.length);
        out.write(content, 0, content.length);
        return out.toByteArray();
    }

    private static byte[] derLength(int length) {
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

    private static String toPem(String type, byte[] der) {
        String encoded = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(der);
        return "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n";
    }

    @Getter
    @AllArgsConstructor
    public static class EphemeralCertBundle {

        private final String certificatePem;
        private final String pkcs1PrivateKeyPem;
        private final String pkcs8PrivateKeyPem;
    }
}
