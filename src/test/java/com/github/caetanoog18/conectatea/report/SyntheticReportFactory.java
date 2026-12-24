package com.github.caetanoog18.conectatea.report;

import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.observation.api.dto.ObservationResponse;
import com.github.caetanoog18.conectatea.report.api.dto.StudentReportResponse;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

final class SyntheticReportFactory {
    private static final Instant FROM = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-02-01T00:00:00Z");
    private SyntheticReportFactory() {}

    static List<StudentReportResponse> batch(int size, int observationCount) {
        if (size < 1 || observationCount < 1) {
            throw new IllegalArgumentException("Batch and observation counts must be positive");
        }

        return IntStream.range(0, size)
                .mapToObj(index -> create(index, observationCount))
                .toList();
    }

    static StudentReportResponse create(int index, int observationCount) {
        UUID studentId = id("student-" + index);
        UUID professionalId = id("professional-" + index);

        String marker = marker(index);
        String content = (
                "Durante a atividade pedagógica, o estudante "
                + "participou das tarefas propostas, demonstrando "
                + "interesse na interação com os colegas e "
                + "na organização dos materiais escolares. "
                + "Foram realizadas atividades de comunicação, "
                + "coordenação motora e acompanhamento educacional. "
                + "O registro contém exclusivamente dados fictícios. "
        ).repeat(3);

        List<ObservationResponse> observations =
                IntStream.rangeClosed(1, observationCount)
                        .mapToObj(number ->
                                new ObservationResponse(
                                        id("observation-" + index + "-" + number),
                                        studentId,
                                        professionalId,
                                        "Profissional Fictício " + index,
                                        ConsentPurpose.EDUCATIONAL_SUPPORT,
                                        "Observação " + number,
                                        marker + " " + content,
                                        FROM.plusSeconds(number),
                                        FROM.plusSeconds(number + 60)
                                )
                        )
                        .toList();

        return new StudentReportResponse(
                id("report-" + index),
                TO,
                new StudentReportResponse.StudentSummary(
                        studentId,
                        "Estudante Fictício " + index,
                        null,
                        "PDF-" + index,
                        2026,
                        "5º ano",
                        "Turma B"
                ),
                new StudentReportResponse.RequesterSummary(
                        professionalId,
                        "Profissional Fictício " + index
                ),
                ConsentPurpose.EDUCATIONAL_SUPPORT,
                FROM,
                TO,
                observations.size(),
                observations
        );
    }

    static String marker(int index) {
        return "MARCADOR" + String.format(
                java.util.Locale.ROOT,
                "%06d",
                index
        ) + "FIM";
    }

    private static UUID id(String value) {
        return UUID.nameUUIDFromBytes(
                value.getBytes(StandardCharsets.UTF_8)
        );
    }
}
