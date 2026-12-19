package com.github.caetanoog18.conectatea.support;

import com.github.caetanoog18.conectatea.guardian.domain.Guardian;
import com.github.caetanoog18.conectatea.guardian.infrastructure.GuardianRepository;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

@Component
public class CryptoFixtures {

    private final JdbcTemplate jdbc;

    private final UserRepository users;

    private final StudentRepository students;

    private final GuardianRepository guardians;

    private final DataLookupService lookup;

    public CryptoFixtures(
            JdbcTemplate jdbc,
            UserRepository users,
            StudentRepository students,
            GuardianRepository guardians,
            DataLookupService lookup
    ) {
        this.jdbc = jdbc;
        this.users = users;
        this.students = students;
        this.guardians = guardians;
        this.lookup = lookup;
    }

    public UUID school() {

        return jdbc.queryForObject("""
                SELECT id
                FROM institutions
                ORDER BY
                    CASE
                        WHEN name = 'Primary school' THEN 0
                        ELSE 1
                    END,
                    id
                LIMIT 1
                """,
                UUID.class
        );
    }

    public byte[] email(String value) {
        return lookup.emailIndex(value);
    }

    public User user(
            String name,
            String email,
            String password,
            String role
    ) {

        return users.saveAndFlush(
                new User(
                        name,
                        email,
                        password,
                        UserRole.valueOf(role),
                        TestCpf.next()
                )
        );
    }

    public Student student(
            String fullName,
            String preferredName,
            LocalDate birthDate,
            String enrollmentNumber,
            int schoolYear,
            String gradeLevel,
            String className,
            String cpf
    ) {

        Student student = new Student(
                fullName,
                preferredName,
                birthDate,
                enrollmentNumber,
                schoolYear,
                gradeLevel,
                className,
                cpf
        );

        student.assignInstitution(school());

        return student;
    }

    public Guardian guardian(
            String fullName,
            String cpf,
            String email,
            String phone,
            UUID userId
    ) {

        Guardian guardian = new Guardian(
                fullName,
                cpf,
                email,
                phone,
                userId
        );

        guardian.assignInstitution(school());

        return guardian;
    }

    public UUID insertStudent(
            UUID institutionId,
            String enrollmentNumber
    ) {

        Student student = new Student(
                "Student " + enrollmentNumber,
                null,
                LocalDate.of(2015, 1, 1),
                enrollmentNumber,
                2026,
                "5º ano",
                null,
                TestCpf.next()
        );

        student.assignInstitution(institutionId);

        return students.saveAndFlush(student).getId();
    }

    public UUID insertGuardian(UUID institutionId, int index) {

        Guardian guardian = new Guardian(
                "Guardian " + index,
                TestCpf.next(),
                null,
                "47999999999",
                null
        );

        guardian.assignInstitution(institutionId);

        return guardians.saveAndFlush(guardian).getId();
    }
}