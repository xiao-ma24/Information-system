package com.campus.clinic.security;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.stereotype.Component;

@Component
public class Passwords {

    private static final SecureRandom RANDOM = new SecureRandom();

    public String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        String saltHex = HexFormat.of().formatHex(salt);
        return saltHex + ":" + HexFormat.of().formatHex(scrypt(password, saltHex));
    }

    public boolean matches(String password, String stored) {
        if (password == null || stored == null || !stored.contains(":")) {
            return false;
        }
        if (password.length() > 72) {
            return false;
        }
        String saltHex = stored.substring(0, stored.indexOf(':'));
        byte[] expected = scrypt(password, saltHex);
        String actual = HexFormat.of().formatHex(expected);
        String target = stored.substring(stored.indexOf(':') + 1);
        return java.security.MessageDigest.isEqual(actual.getBytes(), target.getBytes());
    }

    private byte[] scrypt(String password, String salt) {
        return SCrypt.generate(password.getBytes(java.nio.charset.StandardCharsets.UTF_8),
            salt.getBytes(java.nio.charset.StandardCharsets.UTF_8), 16384, 8, 1, 64);
    }
}
