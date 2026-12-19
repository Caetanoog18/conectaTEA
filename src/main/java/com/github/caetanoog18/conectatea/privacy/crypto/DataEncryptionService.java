package com.github.caetanoog18.conectatea.privacy.crypto;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Map;
import java.util.Objects;

public final class DataEncryptionService {
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final byte FORMAT_VERSION = 1;
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int TAG_LENGTH_BYTES = 16;
    private static final int HEADER_LENGTH = Byte.BYTES + Integer.BYTES + NONCE_LENGTH;

    private final Map<Integer, SecretKey> keys;
    private final int activeKeyVersion;
    private final SecureRandom random = new SecureRandom();

    public DataEncryptionService(Map<Integer, SecretKey> keys, int activeKeyVersion) {
        Objects.requireNonNull(keys, "Keys are required");

        if (activeKeyVersion < 1) {
            throw new IllegalArgumentException("Invalid active key version");
        }

        for (var entry : keys.entrySet()) {
            SecretKey key = entry.getValue();

            if (entry.getKey() == null
                    || entry.getKey() < 1
                    || key == null
                    || !"AES".equalsIgnoreCase(key.getAlgorithm())
                    || key.getEncoded() == null
                    || key.getEncoded().length != 32) {

                throw new IllegalArgumentException(
                        "Invalid AES-256 key configuration"
                );
            }
        }

        if (!keys.containsKey(activeKeyVersion)) {
            throw new IllegalArgumentException(
                    "Active encryption key is unavailable"
            );
        }

        this.keys = Map.copyOf(keys);
        this.activeKeyVersion = activeKeyVersion;
    }

    public byte[] encrypt(
            String plaintext,
            EncryptionContext context
    ) {
        Objects.requireNonNull(plaintext);

        return encryptBytes(
                plaintext.getBytes(StandardCharsets.UTF_8),
                context
        );
    }

    public String decrypt(
            byte[] encrypted,
            EncryptionContext context
    ) {
        return new String(
                decryptBytes(encrypted, context),
                StandardCharsets.UTF_8
        );
    }

    public byte[] encryptBytes(
            byte[] plaintext,
            EncryptionContext context
    ) {
        Objects.requireNonNull(plaintext);
        Objects.requireNonNull(context);

        try {
            byte[] nonce = new byte[NONCE_LENGTH];

            random.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance(
                    TRANSFORMATION
            );

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    keys.get(activeKeyVersion),
                    new GCMParameterSpec(
                            TAG_LENGTH_BITS,
                            nonce
                    )
            );

            cipher.updateAAD(
                    context.associatedData(activeKeyVersion)
            );

            byte[] ciphertext = cipher.doFinal(
                    plaintext
            );

            return ByteBuffer.allocate(
                            HEADER_LENGTH + ciphertext.length
                    )
                    .put(FORMAT_VERSION)
                    .putInt(activeKeyVersion)
                    .put(nonce)
                    .put(ciphertext)
                    .array();

        } catch (GeneralSecurityException exception) {
            throw new DataProtectionException("Unable to protect data", exception);
        }
    }

    public byte[] decryptBytes(
            byte[] encrypted,
            EncryptionContext context
    ) {
        Objects.requireNonNull(encrypted);
        Objects.requireNonNull(context);

        if (encrypted.length
                < HEADER_LENGTH + TAG_LENGTH_BYTES) {

            throw new DataProtectionException(
                    "Invalid protected data"
            );
        }

        ByteBuffer buffer = ByteBuffer.wrap(encrypted);

        byte formatVersion = buffer.get();

        if (formatVersion != FORMAT_VERSION) {
            throw new DataProtectionException(
                    "Unsupported protected data format"
            );
        }

        int keyVersion = buffer.getInt();

        SecretKey key = keys.get(keyVersion);

        if (key == null) {
            throw new DataProtectionException(
                    "Encryption key is unavailable"
            );
        }

        byte[] nonce = new byte[NONCE_LENGTH];

        buffer.get(nonce);

        byte[] ciphertext = new byte[buffer.remaining()];

        buffer.get(ciphertext);

        try {
            Cipher cipher = Cipher.getInstance(
                    TRANSFORMATION
            );

            cipher.init(
                    Cipher.DECRYPT_MODE,
                    key,
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            cipher.updateAAD(context.associatedData(keyVersion));

            return cipher.doFinal(ciphertext);

        } catch (GeneralSecurityException exception) {
            throw new DataProtectionException("Unable to recover protected data", exception);
        }
    }

    public int activeKeyVersion() {
        return activeKeyVersion;
    }
}