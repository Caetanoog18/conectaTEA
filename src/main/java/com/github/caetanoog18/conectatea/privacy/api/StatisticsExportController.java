package com.github.caetanoog18.conectatea.privacy.api;

import com.github.caetanoog18.conectatea.privacy.export.InstitutionStatisticsExportService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statistics")
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = {"enabled", "statistics-enabled"},
        havingValue = "true"
)
public class StatisticsExportController {
    private final InstitutionStatisticsExportService service;

    public StatisticsExportController(InstitutionStatisticsExportService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(
            operationId = "exportAgeGroupStatistics",
            summary = "Exportar distribuição etária",
            description = "Exporta estatísticas agregadas da instituição.",
            tags = {"Estatísticas"}
    )
    @GetMapping(
            value = "/age-groups.csv",
            produces = "text/csv"
    )
    public ResponseEntity<byte[]> export() {

        byte[] result = service.export();

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(
                                "text/csv;charset=UTF-8"
                        )
                )
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"estatisticas.csv\""
                )
                .header(
                        "X-Content-Type-Options",
                        "nosniff"
                )
                .body(result);
    }
}