package com.github.caetanoog18.conectatea.student.infrastructure.cache;

import java.util.OptionalLong;
import java.util.UUID;

public interface StudentCountCache {
    OptionalLong find(UUID institutionId, UUID version);

    void store(UUID institutionId, UUID version, long count);
}