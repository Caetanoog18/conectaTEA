package com.github.caetanoog18.conectatea.timeline.infrastructure;

import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.observation.domain.Observation;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class ObservationTimelineSpecification {

    private ObservationTimelineSpecification() {
    }

    public static Specification<Observation> authorizedPeriod(
            UUID studentId,
            UUID institutionId,
            User viewer,
            boolean cross,
            ConsentPurpose purpose,
            Instant from,
            Instant to
    ) {

        Objects.requireNonNull(studentId);
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(viewer);
        Objects.requireNonNull(purpose);

        UUID viewerId = Objects.requireNonNull(
                viewer.getId()
        );

        UserRole role = Objects.requireNonNull(
                viewer.getRole()
        );

        return (root, query, builder) -> {

            if (query != null
                    && Observation.class.equals(
                    query.getResultType()
            )) {

                root.fetch(
                        "author",
                        JoinType.INNER
                );
            }

            List<Predicate> predicates =
                    new ArrayList<>();

            predicates.add(
                    builder.equal(
                            root.get("student").get("id"),
                            studentId
                    )
            );

            predicates.add(
                    builder.equal(
                            root.get("protectionScope"),
                            institutionId
                    )
            );

            if (role != UserRole.PHYSICIAN
                    && role != UserRole.PSYCHOLOGIST
                    && role != UserRole.PEDAGOGICAL_COORDINATOR
                    && role != UserRole.TEACHER
                    && role != UserRole.AEE_TEACHER) {

                return builder.disjunction();
            }

            Predicate ownObservation = builder.equal(
                    root.get("author").get("id"),
                    viewerId
            );

            Predicate samePurpose = builder.equal(
                    root.get("purpose"),
                    purpose
            );

            Predicate medicalNote = builder.isTrue(
                    root.get("medicalNote")
            );

            Predicate selectedAudience = builder.isMember(
                    role,
                    root.<Set<UserRole>>get("audience")
            );

            Predicate permittedMedicalNote = builder.and(
                    medicalNote,

                    builder.or(
                            ownObservation,
                            selectedAudience
                    ),

                    cross
                            ? builder.conjunction()
                            : samePurpose
            );

            Predicate permittedRegularNote = builder.and(
                    builder.not(medicalNote),

                    role == UserRole.PHYSICIAN && cross
                            ? builder.conjunction()
                            : samePurpose
            );

            predicates.add(
                    builder.or(
                            permittedMedicalNote,
                            permittedRegularNote
                    )
            );

            if (from != null) {

                predicates.add(
                        builder.greaterThanOrEqualTo(
                                root.<Instant>get("occurredAt"),
                                from
                        )
                );
            }

            if (to != null) {

                predicates.add(
                        builder.lessThan(
                                root.<Instant>get("occurredAt"),
                                to
                        )
                );
            }

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}