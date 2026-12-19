package com.github.caetanoog18.conectatea.privacy.crypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.KeyGenerator;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataLookupServiceTest {
    private DataLookupService service;
    private UUID institutionId;
    private static final String TEST_CPF = "12345678909";

    @BeforeEach
    void setUp() throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("HmacSHA256");

        generator.init(256);

        service = new DataLookupService(
                generator.generateKey()
        );

        institutionId = UUID.randomUUID();
    }

    @Test
    void shouldProduceDeterministicIndex() {
        byte[] first = service.cpfIndex(
                institutionId,
                TEST_CPF
        );

        byte[] second = service.cpfIndex(
                institutionId,
                TEST_CPF
        );

        assertThat(first).containsExactly(second);
    }

    @Test
    void shouldSeparateInstitutions() {
        byte[] first = service.cpfIndex(
                institutionId,
                TEST_CPF
        );

        byte[] second = service.cpfIndex(
                UUID.randomUUID(),
                TEST_CPF
        );

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldProduceDifferentIndexesForDifferentValues() {
        byte[] first = service.cpfIndex(
                institutionId,
                TEST_CPF
        );

        byte[] second = service.cpfIndex(
                institutionId,
                "52998224725"
        );

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldProduce32ByteIndex() {
        byte[] index = service.cpfIndex(
                institutionId,
                TEST_CPF
        );

        assertThat(index).hasSize(32);
    }

    @Test
    void shouldRejectUnnormalizedCpf() {
        assertThatThrownBy(
                () -> service.cpfIndex(
                        institutionId,
                        "123.456.789-09"
                )
        ).isInstanceOf(IllegalArgumentException.class);
    }
}