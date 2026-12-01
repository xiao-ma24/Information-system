package cn.faculty;

import static cn.faculty.Core.require;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class Identity {
    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec lookupKey;
    private final SecureRandom random = new SecureRandom();

    Identity(@Value("${faculty.identity-key}") String encryption, @Value("${faculty.lookup-key}") String lookup) {
        byte[] encryptionBytes = Base64.getDecoder().decode(encryption);
        byte[] lookupBytes = Base64.getDecoder().decode(lookup);
        if (encryptionBytes.length != 32 || lookupBytes.length != 32 || encryption.equals(lookup)) {
            throw new IllegalArgumentException("Supply two distinct Base64-encoded 32-byte identity keys");
        }
        encryptionKey = new SecretKeySpec(encryptionBytes, "AES");
        lookupKey = new SecretKeySpec(lookupBytes, "HmacSHA256");
    }

    String normalized(String value) {
        String token = value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
        require(token.matches("DEMO-[A-Z0-9-]{4,32}"), "课程演示请填写 DEMO- 开头的虚构身份核验号。");
        return token;
    }

    String lookup(String value) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(lookupKey);
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    byte[] seal(String value) {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(1 + nonce.length + encrypted.length)
                .put((byte) 1).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    String initialPassword() {
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

