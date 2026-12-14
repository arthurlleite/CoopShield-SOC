package com.coopshield.soc.risk.infrastructure.web;

import com.coopshield.soc.risk.application.RiskAssessmentRepository;
import com.coopshield.soc.risk.domain.RiskAssessment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

/**
 * Leitura das pontuacoes de risco calculadas - satisfaz RF-09/RF-11
 * (fatores de risco explicitos na resposta da API).
 */
@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {

    private final RiskAssessmentRepository repository;

    public RiskController(RiskAssessmentRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/assessments")
    public List<RiskAssessmentResponse> assessments(@RequestParam(required = false) String correlationId) {
        List<RiskAssessment> assessments = correlationId == null
                ? repository.findAll()
                : repository.findByCorrelationId(correlationId);
        return assessments.stream().map(RiskAssessmentResponse::from).toList();
    }

    @GetMapping("/assessments/{assessmentId}")
    public RiskAssessmentResponse assessment(@PathVariable String assessmentId) {
        return parseId(assessmentId)
                .flatMap(repository::findById)
                .map(RiskAssessmentResponse::from)
                .orElseThrow(() -> new NoSuchElementException("Unknown assessment: " + assessmentId));
    }

    /**
     * Um identificador mal formado e tratado como inexistente (404), nunca
     * como erro interno (500) - o cliente nao precisa distinguir os dois casos.
     */
    private static Optional<UUID> parseId(String assessmentId) {
        try {
            return Optional.of(UUID.fromString(assessmentId));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
