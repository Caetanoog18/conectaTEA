package com.github.caetanoog18.conectatea.report;

import com.github.caetanoog18.conectatea.report.infrastructure.StudentReportPdfRenderer;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.util.List;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ParallelReportExecutorTest {
    @Test
    void shouldRejectInvalidWorkerCounts() {
        assertThatThrownBy(
                () -> new ParallelReportExecutor(0)
        ).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(
                () -> new ParallelReportExecutor(5)
        ).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldAcceptAnEmptyBatch() throws Exception {
        try (var executor = new ParallelReportExecutor(2)) {
            assertThat(executor.render(List.of())).isEmpty();
        }
    }

    @Test
    void shouldPreserveReportOrder() throws Exception {
        var reports = SyntheticReportFactory.batch(9, 3);

        try (var executor = new ParallelReportExecutor(4)) {
            var results = executor.render(reports);

            assertThat(results).hasSize(reports.size());

            for (int index = 0; index < reports.size(); index++) {
                assertThat(results.get(index).reportId())
                        .isEqualTo(reports.get(index).reportId());
            }
        }
    }

    @Test
    void shouldGenerateUniqueReports() throws Exception {
        var reports = SyntheticReportFactory.batch(12, 3);

        try (var executor = new ParallelReportExecutor(4)) {
            var results = executor.render(reports);

            assertThat(results)
                    .extracting(
                            ParallelReportExecutor.RenderedReport::reportId
                    )
                    .doesNotHaveDuplicates()
                    .hasSize(12);
        }
    }

    @Test
    void shouldPreserveSequentialContent() throws Exception {
        var reports = SyntheticReportFactory.batch(6, 5);

        try (
                var sequential = new ParallelReportExecutor(1);
                var parallel = new ParallelReportExecutor(4)
        ) {
            var expected = sequential.render(reports);
            var actual = parallel.render(reports);

            assertThat(actual).hasSize(expected.size());

            for (int index = 0; index < expected.size(); index++) {
                assertThat(extract(actual.get(index).pdf()))
                        .isEqualTo(
                                extract(expected.get(index).pdf())
                        );
            }
        }
    }

    @Test
    void shouldIsolateReportContents() throws Exception {
        var reports = SyntheticReportFactory.batch(8, 4);

        try (var executor = new ParallelReportExecutor(4)) {
            var results = executor.render(reports);

            for (int index = 0; index < results.size(); index++) {
                String text = extract(results.get(index).pdf());

                assertThat(text)
                        .contains(SyntheticReportFactory.marker(index))
                        .contains(reports.get(index).reportId().toString());

                for (int other = 0; other < reports.size(); other++) {
                    if (other != index) {
                        assertThat(text)
                                .doesNotContain(
                                        SyntheticReportFactory.marker(other)
                                );
                    }
                }
            }
        }
    }

    @Test
    void shouldPropagateRenderingFailures() {
        var renderer = mock(StudentReportPdfRenderer.class);

        when(renderer.render(any()))
                .thenThrow(new IllegalStateException(
                        "Synthetic rendering failure"
                ));

        var reports = SyntheticReportFactory.batch(3, 2);

        try (var executor = new ParallelReportExecutor(2, renderer)) {
            assertThatThrownBy(() -> executor.render(reports))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void shouldReuseExecutorAcrossBatches() throws Exception {
        var reports = SyntheticReportFactory.batch(5, 2);

        try (var executor = new ParallelReportExecutor(2)) {
            assertThat(executor.render(reports)).hasSize(5);
            assertThat(executor.render(reports)).hasSize(5);
        }
    }

    private String extract(byte[] pdf) throws Exception {
        try (PdfReader reader = new PdfReader(pdf)) {
            PdfTextExtractor extractor =
                    new PdfTextExtractor(reader);

            StringBuilder text = new StringBuilder();

            for (int page = 1;
                 page <= reader.getNumberOfPages();
                 page++) {

                text.append(extractor.getTextFromPage(page))
                        .append('\n');
            }

            return text.toString()
                    .replaceAll("\\s+", " ")
                    .strip();
        }
    }
}
