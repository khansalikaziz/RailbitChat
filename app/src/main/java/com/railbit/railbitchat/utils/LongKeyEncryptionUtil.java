package com.railbit.railbitchat.utils;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

public class LongKeyEncryptionUtil {

    private static final String ALGORITHM = "AES";

    /**
     * Encrypt plain text using long key
     */
    public static String encrypt(String plainText, long key) {
        try {
            SecretKeySpec secretKey = generateKeyFromLong(key);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);

            byte[] encryptedBytes = cipher.doFinal(
                    plainText.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder().encodeToString(encryptedBytes);

        } catch (Exception e) {
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * Decrypt encrypted text using long key
     */
    public static String decrypt(String encryptedText, long key) {
        try {
            SecretKeySpec secretKey = generateKeyFromLong(key);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey);

            byte[] decodedBytes = Base64.getDecoder().decode(encryptedText);
            byte[] decryptedBytes = cipher.doFinal(decodedBytes);

            return new String(decryptedBytes, StandardCharsets.UTF_8);

        } catch (Exception e) {
            throw new RuntimeException("Decryption failed", e);
        }
    }

    /**
     * Converts long key into 128-bit AES key using SHA-256
     */
    private static SecretKeySpec generateKeyFromLong(long key) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");

        byte[] keyBytes = sha.digest(
                String.valueOf(key).getBytes(StandardCharsets.UTF_8)
        );

        // AES-128 (first 16 bytes)
        byte[] aesKey = new byte[16];
        System.arraycopy(keyBytes, 0, aesKey, 0, 16);

        return new SecretKeySpec(aesKey, ALGORITHM);
    }
}

