package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;

public interface ProtectedEntity {
    void protectFields(
            FieldProtectionService protection,
            DataLookupService lookup
    );

    void recoverFields(
            FieldProtectionService protection,
            DataLookupService lookup
    );
}