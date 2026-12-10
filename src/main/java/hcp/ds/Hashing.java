package hcp.ds;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** SHA-256 helper used for report integrity and transaction ids. */
public final class Hashing {
    private Hashing() {}
    public static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
