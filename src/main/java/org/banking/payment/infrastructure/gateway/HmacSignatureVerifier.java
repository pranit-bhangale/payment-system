package org.banking.payment.infrastructure.gateway;

import org.banking.payment.domain.exception.SignatureVerificationException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/**
 * Shared HMAC-SHA256 helper with constant-time comparison to prevent timing attacks.
 */
public final class HmacSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private HmacSignatureVerifier() {
    }

    public static String computeHmacSha256Hex(byte[] payload, String secret) {
        if (secret == null || secret.isBlank()) {
            throw new SignatureVerificationException("Webhook secret is not configured");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] digest = mac.doFinal(payload);
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new SignatureVerificationException("Failed to compute HMAC-SHA256 signature", e);
        }
    }

    public static boolean constantTimeEquals(String expectedHex, String actualHex) {
        if (expectedHex == null || actualHex == null) return false;
        byte[] expected = expectedHex.toLowerCase().getBytes(StandardCharsets.UTF_8);
        byte[] actual = actualHex.toLowerCase().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    public static String headerIgnoreCase(Map<String, String> headers, String targetName) {
        if (headers == null || targetName == null) return null;
        for (var entry : headers.entrySet()) {
            if (targetName.equalsIgnoreCase(entry.getKey())) return entry.getValue();
        }
        return null;
    }
}
