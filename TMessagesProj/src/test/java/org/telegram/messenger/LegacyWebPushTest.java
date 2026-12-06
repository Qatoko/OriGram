package org.telegram.messenger;

import org.junit.Test;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPrivateKeySpec;
import java.util.Base64;

import static org.junit.Assert.assertArrayEquals;

public class LegacyWebPushTest {
    // Public test vector: draft-ietf-webpush-encryption-04, section 5 and appendix A.
    private static final String RECEIVER = "BCEkBjzL8Z3C-oi2Q7oE5t2Np-p7osjGLg93qUP0wvqRT21EEWyf0cQDQcakQMqz4hQKYOQ3il2nNZct4HgAUQU";
    private static final String SENDER = "BNoRDbb84JGm8g5Z5CFxurSqsXWJ11ItfXEWYVLE85Y7CYkDjXsIEc4aqxYaQ1G8BqkXCJ6DPpDrWtdWj_mugHU";
    private static final String AUTH = "R29vIGdvbyBnJyBqb29iIQ";
    private static final String SALT = "lngarbyKfMoi9Z75xYXmkg";
    private static final String CIPHERTEXT = "6nqAQUME8hNqw5J3kl8cpVVJylXKYqZOeseZG8UueKpA";

    private static byte[] b64(String text) {
        return Base64.getUrlDecoder().decode(text);
    }

    private static PrivateKey receiverKey() throws Exception {
        AlgorithmParameters p = AlgorithmParameters.getInstance("EC");
        p.init(new ECGenParameterSpec("secp256r1"));
        return KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(
                new BigInteger(1, b64("9FWl15_QUQAWDaD3k3l50ZBZQJ4au27F1V4F0uLSD_M")),
                p.getParameterSpec(ECParameterSpec.class)));
    }

    private static byte[] envelope() {
        byte[] headers = ("aesgcm\nEncryption: salt=\"" + SALT + "\"\nCrypto-Key: dh=" + SENDER + "\n")
                .getBytes(StandardCharsets.US_ASCII);
        byte[] body = b64(CIPHERTEXT);
        return ByteBuffer.allocate(headers.length + body.length).put(headers).put(body).array();
    }

    @Test
    public void decryptPublishedVector() throws Exception {
        assertArrayEquals(b64("SSBhbSB0aGUgd2FscnVz"), LegacyWebPush.decryptEnvelope(
                envelope(), receiverKey(), b64(RECEIVER), b64(AUTH)));
    }

    @Test(expected = GeneralSecurityException.class)
    public void rejectTamperedCiphertext() throws Exception {
        byte[] bytes = envelope();
        bytes[bytes.length - 1] ^= 1;
        LegacyWebPush.decryptEnvelope(bytes, receiverKey(), b64(RECEIVER), b64(AUTH));
    }

    @Test(expected = GeneralSecurityException.class)
    public void rejectWrongSecret() throws Exception {
        byte[] wrong = b64(AUTH);
        wrong[0] ^= 1;
        LegacyWebPush.decryptEnvelope(envelope(), receiverKey(), b64(RECEIVER), wrong);
    }

    @Test(expected = GeneralSecurityException.class)
    public void rejectMalformedHeader() throws Exception {
        LegacyWebPush.decryptEnvelope("aesgcm\n".getBytes(StandardCharsets.US_ASCII),
                receiverKey(), b64(RECEIVER), b64(AUTH));
    }
}
