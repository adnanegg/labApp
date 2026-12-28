package ma.autovisa.service;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Empreinte salée PBKDF2, au format « itérations:sel:empreinte ». Le mot de passe n'est jamais conservé. */
public final class MotDePasse {
    private static final int ITERATIONS = 120_000;

    private MotDePasse() { }

    public static String empreinte(String motDePasse) {
        byte[] sel = new byte[16];
        new SecureRandom().nextBytes(sel);
        Base64.Encoder b64 = Base64.getEncoder();
        return ITERATIONS + ":" + b64.encodeToString(sel) + ":" + b64.encodeToString(deriver(motDePasse, sel, ITERATIONS));
    }

    public static boolean verifier(String motDePasse, String empreinte) {
        String[] parties = empreinte.split(":");
        byte[] attendu = Base64.getDecoder().decode(parties[2]);
        return MessageDigest.isEqual(attendu, deriver(motDePasse, Base64.getDecoder().decode(parties[1]), Integer.parseInt(parties[0])));
    }

    private static byte[] deriver(String motDePasse, byte[] sel, int iterations) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(motDePasse.toCharArray(), sel, iterations, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
