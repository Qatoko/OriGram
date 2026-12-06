package org.telegram.messenger;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Single-record legacy Web Push aesgcm (draft-ietf-webpush-encryption-04).
 * The Telegram-compatible gateway envelope is:
 * aesgcm LF Encryption: ... LF Crypto-Key: ... LF binary ciphertext.
 * This class performs no I/O and never logs subscription secrets.
 */
public final class LegacyWebPush {
    private static final int MAX_HEADER_BYTES = 4096;

    private LegacyWebPush() {}

    public static byte[] decryptEnvelope(byte[] envelope, PrivateKey receiverPrivate,
                                         byte[] receiverPublic, byte[] authSecret)
            throws GeneralSecurityException {
        int first = newline(envelope, 0);
        int second = newline(envelope, first + 1);
        int third = newline(envelope, second + 1);
        if (!line(envelope, 0, first).equals("aesgcm")) {
            throw new GeneralSecurityException("Unsupported Web Push encoding");
        }
        byte[] salt = parameter(line(envelope, first + 1, second), "Encryption", "salt");
        byte[] sender = parameter(line(envelope, second + 1, third), "Crypto-Key", "dh");
        return decrypt(Arrays.copyOfRange(envelope, third + 1, envelope.length),
                receiverPrivate, receiverPublic, authSecret, sender, salt);
    }

    private static int newline(byte[] bytes, int start) throws GeneralSecurityException {
        for (int i = start; i < Math.min(bytes.length, MAX_HEADER_BYTES); i++) {
            if (bytes[i] == '\n') return i;
        }
        throw new GeneralSecurityException("Missing Web Push header");
    }

    private static String line(byte[] bytes, int start, int end) {
        return new String(bytes, start, end - start, StandardCharsets.US_ASCII).trim();
    }

    private static byte[] parameter(String line, String header, String name)
            throws GeneralSecurityException {
        int colon = line.indexOf(':');
        if (colon < 0 || !header.equalsIgnoreCase(line.substring(0, colon).trim())) {
            throw new GeneralSecurityException("Unexpected Web Push header");
        }
        String value = null;
        for (String part : line.substring(colon + 1).split(";")) {
            int equal = part.indexOf('=');
            if (equal < 0 || !name.equalsIgnoreCase(part.substring(0, equal).trim())) continue;
            if (value != null) throw new GeneralSecurityException("Duplicate Web Push parameter");
            value = part.substring(equal + 1).trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
        }
        if (value == null) throw new GeneralSecurityException("Missing Web Push parameter");
        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException("Invalid Web Push parameter", e);
        }
    }

    static byte[] decrypt(byte[] ciphertext, PrivateKey receiverPrivate, byte[] receiverPublic,
                          byte[] authSecret, byte[] senderPublic, byte[] salt)
            throws GeneralSecurityException {
        if (salt.length != 16 || authSecret.length != 16 || ciphertext.length < 18
                || !isPoint(receiverPublic) || !isPoint(senderPublic)) {
            throw new GeneralSecurityException("Invalid Web Push parameters");
        }
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        ECParameterSpec curve = parameters.getParameterSpec(ECParameterSpec.class);
        ECPoint point = new ECPoint(new BigInteger(1, Arrays.copyOfRange(senderPublic, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(senderPublic, 33, 65)));
        PublicKey sender = KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, curve));
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(receiverPrivate);
        agreement.doPhase(sender, true);
        byte[] shared = agreement.generateSecret();

        byte[] ikm = expand(hmac(authSecret, shared), ascii("Content-Encoding: auth\0"), 32);
        byte[] prk = hmac(salt, ikm);
        byte[] context = ByteBuffer.allocate(6 + 2 + 65 + 2 + 65)
                .put(ascii("P-256\0")).putShort((short) 65).put(receiverPublic)
                .putShort((short) 65).put(senderPublic).array();
        byte[] key = expand(prk, join(ascii("Content-Encoding: aesgcm\0"), context), 16);
        byte[] nonce = expand(prk, join(ascii("Content-Encoding: nonce\0"), context), 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] record = cipher.doFinal(ciphertext);
        if (record.length < 2) throw new GeneralSecurityException("Missing padding length");
        int padding = ((record[0] & 255) << 8) | (record[1] & 255);
        if (padding > record.length - 2) throw new GeneralSecurityException("Invalid padding");
        for (int i = 2; i < 2 + padding; i++) {
            if (record[i] != 0) throw new GeneralSecurityException("Invalid padding");
        }
        return Arrays.copyOfRange(record, 2 + padding, record.length);
    }

    private static boolean isPoint(byte[] point) {
        return point.length == 65 && point[0] == 4;
    }

    public static byte[] encodePublicKey(ECPublicKey key) {
        byte[] raw = new byte[65];
        raw[0] = 4;
        putCoordinate(raw, 1, key.getW().getAffineX());
        putCoordinate(raw, 33, key.getW().getAffineY());
        return raw;
    }

    private static void putCoordinate(byte[] raw, int offset, BigInteger coordinate) {
        byte[] bytes = coordinate.toByteArray();
        int count = Math.min(32, bytes.length);
        System.arraycopy(bytes, bytes.length - count, raw, offset + 32 - count, count);
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] join(byte[] a, byte[] b) {
        return ByteBuffer.allocate(a.length + b.length).put(a).put(b).array();
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] expand(byte[] prk, byte[] info, int length) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, join(info, new byte[]{1})), length);
    }
}
