package com.github.caetanoog18.conectatea.report.infrastructure;

import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.report.api.dto.StudentReportResponse;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;

import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

@Component
public class StudentReportPdfRenderer {

    private static final Color PRIMARY =
            new Color(0x2456D8);

    private static final Color TEXT =
            new Color(0x172B49);

    private static final Color MUTED =
            new Color(0x52647E);

    private static final Color SURFACE =
            new Color(0xEFF4FF);

    private static final Color BORDER =
            new Color(0xDCE4F0);

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter
                    .ofPattern("dd/MM/yyyy HH:mm")
                    .withZone(
                            ZoneId.of("America/Sao_Paulo")
                    );

    public byte[] render(
            StudentReportResponse report
    ) {

        Document document = new Document(
                PageSize.A4,
                48,
                48,
                48,
                60
        );

        try (
                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {

            BaseFont regular = BaseFont.createFont(
                    "fonts/Inter-Regular.ttf",
                    BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED
            );

            BaseFont bold = BaseFont.createFont(
                    "fonts/Inter-Bold.ttf",
                    BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED
            );

            Font title = new Font(
                    bold,
                    21,
                    Font.NORMAL,
                    TEXT
            );

            Font heading = new Font(
                    bold,
                    13,
                    Font.NORMAL,
                    PRIMARY
            );

            Font body = new Font(
                    regular,
                    10.5f,
                    Font.NORMAL,
                    TEXT
            );

            Font small = new Font(
                    regular,
                    9,
                    Font.NORMAL,
                    MUTED
            );

            Font footer = new Font(
                    regular,
                    8,
                    Font.NORMAL,
                    MUTED
            );

            PdfWriter writer = PdfWriter.getInstance(
                    document,
                    output
            );

            writer.setPageEvent(
                    new ReportFooter(
                            report.reportId(),
                            footer
                    )
            );

            document.addTitle(
                    "ConectaTEA - Relatório de acompanhamento"
            );

            document.addCreator("ConectaTEA API");

            document.open();

            try {

                addHeader(
                        document,
                        writer,
                        report,
                        bold,
                        title,
                        body,
                        small
                );

                addStudentInformation(
                        document,
                        report,
                        heading,
                        body,
                        small
                );

                addObservations(
                        document,
                        report,
                        heading,
                        body,
                        small,
                        footer
                );

                add(
                        document,
                        "Documento de acompanhamento elaborado " +
                                "a partir dos registros autorizados. " +
                                "Uso restrito à finalidade indicada.",
                        small
                );

            } finally {
                document.close();
            }

            return output.toByteArray();

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "PDF generation failed",
                    exception
            );
        }
    }

    private void addHeader(
            Document document,
            PdfWriter writer,
            StudentReportResponse report,
            BaseFont bold,
            Font title,
            Font body,
            Font small
    ) throws Exception {

        Image ribbon = Image.getInstance(
                Objects.requireNonNull(
                        getClass().getResource(
                                "/branding/ribbon.png"
                        ),
                        "Branding ribbon is missing"
                )
        );

        ribbon.scaleToFit(27, 31);

        ribbon.setAbsolutePosition(48, 770);

        writer.getDirectContent().addImage(ribbon);

        Paragraph brand = new Paragraph(
                "Conecta",
                new Font(
                        bold,
                        15,
                        Font.NORMAL,
                        TEXT
                )
        );

        brand.add(
                new Chunk(
                        "TEA",
                        new Font(
                                bold,
                                15,
                                Font.NORMAL,
                                PRIMARY
                        )
                )
        );

        brand.setIndentationLeft(33);

        brand.setSpacingAfter(16);

        document.add(brand);

        ColumnText.showTextAligned(
                writer.getDirectContent(),
                Element.ALIGN_RIGHT,
                new Phrase(
                        "USO RESTRITO    /    " +
                                format(report.generatedAt()),
                        small
                ),
                document.right(),
                776,
                0
        );

        add(
                document,
                "Relatório de acompanhamento",
                title
        );

        boolean integratedMonitoring =
                report.observations()
                        .stream()
                        .anyMatch(
                                item ->
                                        item.purpose()
                                                != report.purpose()
                        );

        String purpose = integratedMonitoring
                ? "Acompanhamento integrado"
                : purposeLabel(report.purpose());

        add(
                document,
                displayValue(report.student().school())
                        + "   •   "
                        + purpose,
                body
        );
    }

    private static void addStudentInformation(
            Document document,
            StudentReportResponse report,
            Font heading,
            Font body,
            Font small
    ) {

        var student = report.student();

        PdfPTable table = new PdfPTable(
                new float[]{54, 46}
        );

        table.setWidthPercentage(100);

        table.setSpacingBefore(7);

        table.setSpacingAfter(16);

        field(
                table,
                "ESTUDANTE",
                student.fullName(),
                small,
                heading
        );

        field(
                table,
                "IDADE NA EMISSÃO",
                student.age(),
                small,
                body
        );

        field(
                table,
                "NOME PREFERIDO",
                student.preferredName(),
                small,
                body
        );

        field(
                table,
                "MATRÍCULA",
                student.enrollmentNumber(),
                small,
                body
        );

        field(
                table,
                "ANO LETIVO / SÉRIE / TURMA",
                student.schoolYear()
                        + "  •  "
                        + displayValue(student.gradeLevel())
                        + "  •  "
                        + displayValue(student.className()),
                small,
                body
        );

        field(
                table,
                "SOLICITADO POR",
                report.generatedBy().fullName(),
                small,
                body
        );

        field(
                table,
                "INÍCIO INCLUÍDO",
                format(report.from()),
                small,
                body
        );

        field(
                table,
                "FIM EXCLUÍDO",
                format(report.to()),
                small,
                body
        );

        field(
                table,
                "PERFIL ATUAL DOS AUTORES",
                authorProfileLabel(report),
                small,
                body
        );

        field(
                table,
                "TOTAL DE OBSERVAÇÕES",
                String.valueOf(
                        report.totalObservations()
                ),
                small,
                heading
        );

        document.add(table);
    }

    private static String authorProfileLabel(
            StudentReportResponse report
    ) {

        if (report.authorProfile() == null) {
            return "Todos os perfis autorizados";
        }

        return report.authorProfile().label();
    }

    private static void addObservations(
            Document document,
            StudentReportResponse report,
            Font heading,
            Font body,
            Font small,
            Font footer
    ) {

        add(
                document,
                "Observações: " + report.totalObservations(),
                heading
        );

        add(
                document,
                "Horários de Brasília",
                small
        );

        if (report.observations().isEmpty()) {

            String message = report.authorProfile() == null
                    ? "Nenhuma observação encontrada " +
                    "no período autorizado."
                    : "Nenhuma observação autorizada foi " +
                    "encontrada para o perfil e o período " +
                    "selecionados.";

            add(
                    document,
                    message,
                    body
            );

            return;
        }

        int number = 1;

        for (var observation : report.observations()) {

            String observationTitle =
                    number++
                            + ". "
                            + displayObservationTitle(
                            observation.title()
                    );

            String metadata =
                    displayValue(
                            observation.authorName()
                    )
                            + "   •   Ocorrência: "
                            + format(
                            observation.occurredAt()
                    )
                            + "   •   Registro: "
                            + format(
                            observation.createdAt()
                    );

            String observationId =
                    "ID da observação: "
                            + observation.id();

            addObservationHeader(
                    document,
                    observationTitle,
                    metadata,
                    observationId,
                    heading,
                    small,
                    footer
            );

            addObservationContent(
                    document,
                    observation.content(),
                    body
            );
        }
    }

    private static String displayObservationTitle(
            String title
    ) {

        if (title == null || title.isBlank()) {
            return "Observação";
        }

        return title.strip();
    }

    private static void addObservationHeader(
            Document document,
            String title,
            String metadata,
            String observationId,
            Font heading,
            Font small,
            Font footer
    ) {

        PdfPTable table = new PdfPTable(1);

        table.setWidthPercentage(100);

        table.setSpacingBefore(10);

        table.setSpacingAfter(7);

        table.setKeepTogether(true);

        PdfPCell cell = new PdfPCell();

        cell.setBorder(Rectangle.NO_BORDER);

        cell.setPadding(0);

        cell.setUseAscender(true);

        cell.setUseDescender(true);

        Paragraph titleParagraph = new Paragraph(
                checked(title, heading),
                heading
        );

        titleParagraph.setLeading(0, 1.35f);

        titleParagraph.setSpacingAfter(5);

        titleParagraph.setAlignment(
                Element.ALIGN_LEFT
        );

        cell.addElement(titleParagraph);

        Paragraph metadataParagraph = new Paragraph(
                checked(metadata, small),
                small
        );

        metadataParagraph.setLeading(0, 1.35f);

        metadataParagraph.setSpacingAfter(4);

        metadataParagraph.setAlignment(
                Element.ALIGN_LEFT
        );

        cell.addElement(metadataParagraph);

        Paragraph idParagraph = new Paragraph(
                checked(observationId, footer),
                footer
        );

        idParagraph.setLeading(0, 1.35f);

        idParagraph.setSpacingAfter(2);

        idParagraph.setAlignment(
                Element.ALIGN_LEFT
        );

        cell.addElement(idParagraph);

        table.addCell(cell);

        document.add(table);
    }

    private static void addObservationContent(
            Document document,
            String content,
            Font font
    ) {

        String normalized = checked(
                content,
                font
        );

        for (String line : normalized.split("\\n+")) {

            if (line.isBlank()) {
                continue;
            }

            Paragraph paragraph = new Paragraph(
                    line.strip(),
                    font
            );

            paragraph.setAlignment(
                    Element.ALIGN_JUSTIFIED
            );

            paragraph.setLeading(0, 1.55f);

            paragraph.setFirstLineIndent(22);

            paragraph.setSpacingAfter(6);

            document.add(paragraph);
        }
    }

    private static void field(
            PdfPTable table,
            String label,
            String value,
            Font labelFont,
            Font valueFont
    ) {

        PdfPCell cell = new PdfPCell();

        cell.setBackgroundColor(SURFACE);

        cell.setBorderColor(Color.WHITE);

        cell.setBorderWidth(1);

        cell.setPadding(10);

        cell.addElement(
                new Paragraph(
                        label,
                        labelFont
                )
        );

        cell.addElement(
                new Paragraph(
                        checked(
                                displayValue(value),
                                valueFont
                        ),
                        valueFont
                )
        );

        table.addCell(cell);
    }

    private static void add(
            Document document,
            String value,
            Font font
    ) {

        Paragraph paragraph = new Paragraph(
                checked(value, font),
                font
        );

        paragraph.setLeading(0, 1.35f);

        paragraph.setSpacingAfter(7);

        paragraph.setAlignment(
                Element.ALIGN_LEFT
        );

        document.add(paragraph);
    }

    private static String checked(
            String value,
            Font font
    ) {

        String text = Normalizer.normalize(
                        value,
                        Normalizer.Form.NFC
                )
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\t", "    ");

        boolean unsupported = text
                .codePoints()
                .anyMatch(
                        codePoint ->
                                codePoint != '\n'
                                        && !font.getBaseFont()
                                        .charExists(codePoint)
                );

        if (unsupported) {

            throw new ResponseStatusException(
                    HttpStatus.valueOf(422),
                    "Report contains characters unsupported by the PDF font"
            );
        }

        return text;
    }

    private static String displayValue(
            String value
    ) {

        return value == null || value.isBlank()
                ? "Não informado"
                : value;
    }

    private static String format(
            Instant value
    ) {

        return DATE_TIME.format(value);
    }

    private static String purposeLabel(
            ConsentPurpose purpose
    ) {

        return switch (purpose) {

            case EDUCATIONAL_SUPPORT ->
                    "Apoio educacional";

            case MULTIPROFESSIONAL_MONITORING ->
                    "Acompanhamento multiprofissional";

            default ->
                    throw new IllegalArgumentException(
                            "Unsupported report purpose"
                    );
        };
    }

    private static final class ReportFooter
            extends PdfPageEventHelper {

        private final UUID reportId;

        private final Font font;

        private ReportFooter(
                UUID reportId,
                Font font
        ) {

            this.reportId = reportId;

            this.font = font;
        }

        @Override
        public void onEndPage(
                PdfWriter writer,
                Document document
        ) {

            var canvas = writer.getDirectContent();

            canvas.saveState();

            int[] colors = {
                    0x2456D8,
                    0x7454C8,
                    0xE65362,
                    0xF8C84A
            };

            for (int index = 0;
                 index < colors.length;
                 index++) {

                canvas.setColorFill(
                        new Color(colors[index])
                );

                canvas.rectangle(
                        document.left() + index * 36,
                        814,
                        36,
                        4
                );

                canvas.fill();
            }

            canvas.setColorFill(BORDER);

            canvas.rectangle(
                    document.left(),
                    44,
                    document.right() - document.left(),
                    1
            );

            canvas.fill();

            canvas.restoreState();

            ColumnText.showTextAligned(
                    canvas,
                    Element.ALIGN_LEFT,
                    new Phrase(
                            "ConectaTEA | " + reportId,
                            font
                    ),
                    document.left(),
                    28,
                    0
            );

            ColumnText.showTextAligned(
                    canvas,
                    Element.ALIGN_RIGHT,
                    new Phrase(
                            "Página " + writer.getPageNumber(),
                            font
                    ),
                    document.right(),
                    28,
                    0
            );
        }
    }
}