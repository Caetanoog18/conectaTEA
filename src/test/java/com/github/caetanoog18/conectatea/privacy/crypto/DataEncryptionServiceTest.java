package com.github.caetanoog18.conectatea.privacy.crypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.ArrayList;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataEncryptionServiceTest {
    private SecretKey firstKey;
    private SecretKey secondKey;
    private DataEncryptionService service;
    private EncryptionContext context;

    @BeforeEach
    void setUp() throws Exception {
        firstKey = generateKey();

        secondKey = generateKey();

        service = new DataEncryptionService(
                Map.of(1, firstKey),
                1
        );

        context = new EncryptionContext(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "observations.content"
        );
    }

    @Test
    void shouldEncryptAndDecryptText() {
        String original =
                "Observação pedagógica fictícia.";

        byte[] encrypted = service.encrypt(
                original,
                context
        );

        assertThat(service.decrypt(encrypted, context))
                .isEqualTo(original);
    }

    @Test
    void shouldPreserveUnicode() {
        String original =
                "Educação, atenção, João e comunicação.";

        byte[] encrypted = service.encrypt(
                original,
                context
        );

        assertThat(service.decrypt(encrypted, context))
                .isEqualTo(original);
    }

    @Test
    void shouldEncryptBinaryContent() {
        byte[] original = {
                0, 1, 2, 3, 4, 5, -1, -128
        };

        byte[] encrypted = service.encryptBytes(
                original,
                context
        );

        assertThat(
                service.decryptBytes(encrypted, context)
        ).containsExactly(original);
    }

    @Test
    void shouldUseDifferentNonces() {
        byte[] first = service.encrypt(
                "Mesmo conteúdo",
                context
        );

        byte[] second = service.encrypt(
                "Mesmo conteúdo",
                context
        );

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldRejectModifiedCiphertext() {
        byte[] encrypted = service.encrypt(
                "Conteúdo fictício",
                context
        );

        encrypted[encrypted.length - 1] ^= 1;

        assertThatThrownBy(
                () -> service.decrypt(encrypted, context)
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldRejectDifferentInstitution() {
        byte[] encrypted = service.encrypt(
                "Registro institucional",
                context
        );

        var other = new EncryptionContext(
                UUID.randomUUID(),
                context.recordId(),
                context.field()
        );

        assertThatThrownBy(
                () -> service.decrypt(encrypted, other)
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldRejectDifferentRecord() {
        byte[] encrypted = service.encrypt(
                "Registro fictício",
                context
        );

        var other = new EncryptionContext(
                context.institutionId(),
                UUID.randomUUID(),
                context.field()
        );

        assertThatThrownBy(
                () -> service.decrypt(encrypted, other)
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldRejectDifferentField() {
        byte[] encrypted = service.encrypt(
                "Registro fictício",
                context
        );

        var other = new EncryptionContext(
                context.institutionId(),
                context.recordId(),
                "observations.title"
        );

        assertThatThrownBy(
                () -> service.decrypt(encrypted, other)
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldSupportKeyRotation() {
        byte[] previous = service.encrypt(
                "Registro anterior",
                context
        );

        var rotated = new DataEncryptionService(
                Map.of(
                        1, firstKey,
                        2, secondKey
                ),
                2
        );

        byte[] current = rotated.encrypt(
                "Registro atual",
                context
        );

        assertThat(rotated.decrypt(previous, context))
                .isEqualTo("Registro anterior");

        assertThat(rotated.decrypt(current, context))
                .isEqualTo("Registro atual");

        assertThat(rotated.activeKeyVersion())
                .isEqualTo(2);
    }

    @Test
    void shouldRejectUnavailableKey() {
        byte[] encrypted = service.encrypt(
                "Registro anterior",
                context
        );

        var rotated = new DataEncryptionService(
                Map.of(2, secondKey),
                2
        );

        assertThatThrownBy(
                () -> rotated.decrypt(encrypted, context)
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldRejectInvalidPayload() {
        assertThatThrownBy(
                () -> service.decrypt(
                        new byte[]{1, 2, 3},
                        context
                )
        ).isInstanceOf(DataProtectionException.class);
    }

    @Test
    void shouldSupportConcurrentOperations()
            throws Exception {

        try (var executor =
                     Executors.newFixedThreadPool(4)) {

            var results =
                    new ArrayList<Future<Boolean>>();

            for (int i = 0; i < 100; i++) {
                int index = i;

                results.add(
                        executor.submit(() -> {
                            String original =
                                    "Registro fictício " + index;

                            byte[] encrypted =
                                    service.encrypt(
                                            original,
                                            context
                                    );

                            return original.equals(
                                    service.decrypt(
                                            encrypted,
                                            context
                                    )
                            );
                        })
                );
            }

            for (var result : results) {
                assertThat(result.get()).isTrue();
            }
        }
    }

    private static SecretKey generateKey() throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");

        generator.init(256);

        return generator.generateKey();
    }
}