package cn.ustb.lib.common;

import java.security.MessageDigest;
import java.util.HexFormat;

public final class PasswordUtil {

	private PasswordUtil() {
	}

	public static String salt() {
		return HexFormat.of().formatHex(randomBytes(8));
	}

	public static String hash(String salt, String raw) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(md.digest((salt + raw).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static byte[] randomBytes(int n) {
		byte[] b = new byte[n];
		new java.security.SecureRandom().nextBytes(b);
		return b;
	}
}
