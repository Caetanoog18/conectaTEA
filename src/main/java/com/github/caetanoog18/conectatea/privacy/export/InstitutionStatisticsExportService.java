package com.github.caetanoog18.conectatea.privacy.export;

import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class InstitutionStatisticsExportService {

    private static final ZoneId BRAZIL =
            ZoneId.of("America/Sao_Paulo");

    private final JdbcTemplate jdbc;

    private final CurrentInstitutionService institutions;

    private final FieldProtectionService protection;

    private final AnonymousStatisticsCsvService csv;

    private final Clock clock;

    public InstitutionStatisticsExportService(
            JdbcTemplate jdbc,
            CurrentInstitutionService institutions,
            FieldProtectionService protection,
            AnonymousStatisticsCsvService csv,
            Clock clock
    ) {
        this.jdbc = jdbc;
        this.institutions = institutions;
        this.protection = protection;
        this.csv = csv;
        this.clock = clock;
    }

    @Transactional
    public byte[] export() {

        UUID institutionId =
                institutions.requireAdministrator();

        UUID actorId =
                institutions.getCurrent().userId();

        List<LocalDate> birthDates = jdbc.query("""
                SELECT
                    id,
                    birth_date_encrypted
                FROM students
                WHERE institution_id = ?
                  AND active = TRUE
                """,
                (resultSet, rowNumber) -> {

                    UUID studentId = resultSet.getObject(
                            "id",
                            UUID.class
                    );

                    byte[] encrypted = resultSet.getBytes(
                            "birth_date_encrypted"
                    );

                    if (encrypted == null) {
                        throw new IllegalStateException(
                                "Student protection is incomplete"
                        );
                    }

                    String recovered = protection.recoverText(
                            institutionId,
                            studentId,
                            ProtectedField.STUDENT_BIRTH_DATE,
                            encrypted
                    );

                    return LocalDate.parse(recovered);
                },
                institutionId
        );

        LocalDate referenceDate = LocalDate.now(
                clock.withZone(BRAZIL)
        );

        byte[] result = csv.export(
                birthDates,
                referenceDate
        );

        jdbc.update("""
                INSERT INTO statistics_export_audit (
                    id,
                    institution_id,
                    actor_user_id,
                    export_type
                )
                VALUES (?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                institutionId,
                actorId,
                "AGE_GROUP_CSV"
        );

        return result;
    }
}