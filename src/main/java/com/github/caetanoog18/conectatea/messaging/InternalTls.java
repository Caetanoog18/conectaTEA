package com.github.caetanoog18.conectatea.messaging;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Arrays;

public final class InternalTls {
    private InternalTls() {}

    public static SSLContext create(String identity, String trustedPeer) throws Exception {
        Path directory = Path.of("/run/secrets");

        char[] password = Files.readString(directory.resolve("notification-pass")).strip().toCharArray();

        try {
            KeyStore keys = KeyStore.getInstance(
                    directory.resolve(identity + ".p12").toFile(),
                    password
            );

            KeyStore trust = KeyStore.getInstance(
                    directory.resolve(trustedPeer + ".trust").toFile(),
                    password
            );

            KeyManagerFactory keyManagers =
                    KeyManagerFactory.getInstance(
                            KeyManagerFactory.getDefaultAlgorithm()
                    );

            keyManagers.init(keys, password);

            TrustManagerFactory trustManagers =
                    TrustManagerFactory.getInstance(
                            TrustManagerFactory.getDefaultAlgorithm()
                    );

            trustManagers.init(trust);

            SSLContext context = SSLContext.getInstance("TLS");

            context.init(
                    keyManagers.getKeyManagers(),
                    trustManagers.getTrustManagers(),
                    null
            );

            return context;
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}