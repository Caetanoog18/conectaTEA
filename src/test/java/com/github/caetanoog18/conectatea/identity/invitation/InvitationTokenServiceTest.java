package com.github.caetanoog18.conectatea.identity.invitation;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InvitationTokenServiceTest {
    private final InvitationTokenService tokens = new InvitationTokenService();

    @Test
    void shouldGenerateUrlSafeToken() {
        String token = tokens.generate();

        assertThat(token)
                .hasSize(43)
                .matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void shouldGenerateDifferentTokens() {
        Set<String> generated = new HashSet<>();

        for (int index = 0; index < 1000; index++) {
            generated.add(tokens.generate());
        }

        assertThat(generated).hasSize(1000);
    }

    @Test
    void shouldGenerateConsistentHash() {
        String token = tokens.generate();

        assertThat(tokens.hash(token)).isEqualTo(tokens.hash(token));
    }

    @Test
    void shouldGenerateDifferentHashes() {
        String first = tokens.generate();
        String second = tokens.generate();

        assertThat(tokens.hash(first)).isNotEqualTo(tokens.hash(second));
    }

    @Test
    void shouldGenerateSha256Hash() {
        assertThat(tokens.hash("abc"))
                .isEqualTo(
                        "ba7816bf8f01cfea414140de5dae2223"
                                + "b00361a396177a9cb410ff61f20015ad"
                );
    }
}