package eu.oberon.oss.app.aw.auth.config;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Utility class for reading RSA key pairs from base64 encoded private and public keys.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public final class JwtKeyUtils {

    private JwtKeyUtils() {
    }

    /**
     * Reads a key pair from the given base64 encoded private and public keys.
     * <p>
     * A validation will be done to ensure the data encrypted with the public key can be decrypted with the private key.
     *
     * @param privateKeyBase64 the base64 encoded private key
     * @param publicKeyBase64  the base64 encoded public key
     *
     * @return the key pair
     *
     * @throws IllegalStateException if the private or public key is invalid (e.g. invalid base64 encoding, invalid key format or length)
     * @since 1.0.0
     */
    public static KeyPair readKeyPair(String privateKeyBase64, String publicKeyBase64) {
        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            RSAPrivateKey privateKey = (RSAPrivateKey) keyFactory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKeyBase64)));
            RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64)));
            if (privateKey.getModulus().bitLength() < 2048 || publicKey.getModulus().bitLength() < 2048) {
                throw new IllegalStateException("JWT RSA keys must be at least 2048 bits");
            }

            byte[] keyPairMessageCheck = "ansible-wizard-jwt-key-check".getBytes(StandardCharsets.UTF_8);
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(privateKey);
            signer.update(keyPairMessageCheck);

            byte[] signature = signer.sign();
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(keyPairMessageCheck);
            if (!verifier.verify(signature)) {
                throw new IllegalStateException("Configured JWT private and public keys do not match");
            }

            return new KeyPair(publicKey, privateKey);
        } catch (IllegalArgumentException | GeneralSecurityException exception) {
            throw new IllegalStateException("Invalid Base64-encoded RSA JWT key configuration", exception);
        }
    }
}