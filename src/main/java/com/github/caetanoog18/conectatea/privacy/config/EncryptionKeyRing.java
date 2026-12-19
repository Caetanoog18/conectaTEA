package com.github.caetanoog18.conectatea.privacy.config;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public final class EncryptionKeyRing {
    private EncryptionKeyRing() {
    }

    public static DataEncryptionService load(Map<Integer, Path> files, int activeVersion) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("Encryption keys are required");
        }

        Map<Integer, SecretKey> keys = new HashMap<>();

        for (var entry : files.entrySet()) {

            int version = entry.getKey();

            if (version < 1) {
                throw new IllegalArgumentException("Invalid encryption key version");
            }

            SecretKey key = read(entry.getValue());

            if (keys.containsValue(key)) {
                throw new IllegalArgumentException("Duplicated encryption key");
            }

            keys.put(version, key);
        }

        return new DataEncryptionService(keys, activeVersion);
    }

    private static SecretKey read(Path path) {
        if (path == null || !Files.isRegularFile(path) || !Files.isReadable(path)) {

            throw new IllegalStateException("Encryption key is unavailable");
        }

        byte[] decoded = null;

        try {
            String encoded = Files.readString(path).strip();

            decoded = Base64.getDecoder().decode(encoded);

            if (decoded.length != 32) {
                throw new IllegalArgumentException("Expected a 256-bit encryption key");
            }

            return new SecretKeySpec(decoded, "AES");

        } catch (IOException exception) {

            throw new IllegalStateException("Unable to read encryption key", exception);

        } finally {

            if (decoded != null) {
                Arrays.fill(decoded, (byte) 0);
            }
        }
    }
}