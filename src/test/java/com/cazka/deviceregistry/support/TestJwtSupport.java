package com.cazka.deviceregistry.support;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public final class TestJwtSupport {

    private static final KeyPair KEY_PAIR = generateKeyPair();

    private TestJwtSupport() {}

    public static String publicKeyPem() {
        RSAPublicKey publicKey = (RSAPublicKey) KEY_PAIR.getPublic();
        String base64 = Base64.getEncoder().encodeToString(publicKey.getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + base64 + "\n-----END PUBLIC KEY-----";
    }

    public static String signAccessToken(UUID userId, String username, String role) {
        try {
            Instant now = Instant.now();
            JWTClaimsSet claims =
                    new JWTClaimsSet.Builder()
                            .subject(userId.toString())
                            .issuer("cazka-auth-service")
                            .audience(List.of("cazka-api"))
                            .issueTime(Date.from(now))
                            .expirationTime(Date.from(now.plusSeconds(900)))
                            .jwtID(UUID.randomUUID().toString())
                            .claim("username", username)
                            .claim("role", role)
                            .build();

            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner((RSAPrivateKey) KEY_PAIR.getPrivate()));
            return jwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign test JWT", ex);
        }
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA test keypair", ex);
        }
    }
}
