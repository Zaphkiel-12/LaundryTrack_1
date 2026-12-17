package laundrytrack;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Pass {
    static final int ITER = 65536;

    public static String hash(String pw) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Base64.Encoder e = Base64.getEncoder();
        return "pbkdf2$" + ITER + "$" + e.encodeToString(salt) + "$" + e.encodeToString(pbk(pw, salt, ITER));
    }

    public static boolean check(String pw, String stored) {
        try {
            String[] p = stored.split("\\$");
            if (p.length != 4) return false;
            byte[] salt = Base64.getDecoder().decode(p[2]);
            byte[] want = Base64.getDecoder().decode(p[3]);
            return MessageDigest.isEqual(want, pbk(pw, salt, Integer.parseInt(p[1])));
        } catch (Exception e) { return false; }
    }

    static byte[] pbk(String pw, byte[] salt, int it) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(pw.toCharArray(), salt, it, 256)).getEncoded();
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
