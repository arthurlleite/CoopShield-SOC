package com.coopshield.soc.dataprotection.infrastructure.web;

import com.coopshield.soc.dataprotection.application.DataProtectionService;
import com.coopshield.soc.dataprotection.application.DetokenizationCommand;
import com.coopshield.soc.dataprotection.application.DetokenizationResult;
import com.coopshield.soc.dataprotection.application.DetokenizationService;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.sharedkernel.identity.AuthenticatedPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * API de protecao de dados. Perfis (aplicados em SecurityConfig, modulo app,
 * conforme docs/architecture/roles-permissions.md):
 * <ul>
 *   <li>{@code POST /detokenize} e {@code POST /classify}: SOC_ANALYST, SOC_MANAGER, AUDITOR;</li>
 *   <li>{@code GET /detokenizations}: AUDITOR, SOC_MANAGER (consulta de trilha).</li>
 * </ul>
 * O servico de destokenizacao reaplica a regra de perfil (defesa em
 * profundidade) e audita toda tentativa. Toda resposta sai com
 * {@code Cache-Control: no-store}.
 */
@RestController
@RequestMapping("/api/v1/data-protection")
public class DataProtectionController {

    static final int MAX_CLASSIFY_FIELDS = 100;
    static final int MAX_CLASSIFY_VALUE_LENGTH = 1000;

    private final DetokenizationService detokenizationService;
    private final DataProtectionService dataProtectionService;

    public DataProtectionController(DetokenizationService detokenizationService,
                                    DataProtectionService dataProtectionService) {
        this.detokenizationService = detokenizationService;
        this.dataProtectionService = dataProtectionService;
    }

    @PostMapping("/detokenize")
    public ResponseEntity<?> detokenize(@RequestBody DetokenizeRequest request,
                                        @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        DetokenizationResult result = detokenizationService.detokenize(new DetokenizationCommand(
                principal == null ? null : principal.username(),
                principal == null ? null : principal.role(),
                request.token(), request.justification(), request.correlationId()));
        if (result.granted()) {
            return noStore(HttpStatus.OK).body(DetokenizeResponse.from(result));
        }
        return denial(result);
    }

    @GetMapping("/detokenizations")
    public ResponseEntity<List<DetokenizationRecordResponse>> detokenizations(
            @RequestParam(required = false) String actor, @RequestParam(defaultValue = "50") int limit) {
        return noStore(HttpStatus.OK).body(detokenizationService.recent(actor, limit).stream()
                .map(DetokenizationRecordResponse::from).toList());
    }

    @PostMapping("/classify")
    public ResponseEntity<?> classify(@RequestBody ClassifyRequest request) {
        Map<String, String> fields = request.fields() == null ? Map.of() : request.fields();
        if (fields.size() > MAX_CLASSIFY_FIELDS || fields.entrySet().stream().anyMatch(entry ->
                entry.getKey() == null || (entry.getValue() != null && entry.getValue().length() > MAX_CLASSIFY_VALUE_LENGTH))) {
            return noStore(HttpStatus.BAD_REQUEST).body(new DataProtectionErrorResponse("invalid_request",
                    "Envie no maximo " + MAX_CLASSIFY_FIELDS + " campos com ate " + MAX_CLASSIFY_VALUE_LENGTH
                            + " caracteres cada.", null));
        }
        return noStore(HttpStatus.OK).body(ClassifyResponse.from(dataProtectionService.preview(fields)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<DataProtectionErrorResponse> unreadableBody() {
        return noStore(HttpStatus.BAD_REQUEST).body(new DataProtectionErrorResponse("invalid_request",
                "Corpo da requisicao ausente ou invalido.", null));
    }

    private static ResponseEntity<DataProtectionErrorResponse> denial(DetokenizationResult result) {
        DetokenizationDenialReason reason = result.reason();
        HttpStatus status = statusFor(reason);
        return noStore(status).body(new DataProtectionErrorResponse(reason.name().toLowerCase(), messageFor(reason),
                result.requestId().toString()));
    }

    static HttpStatus statusFor(DetokenizationDenialReason reason) {
        return switch (reason) {
            case ROLE_NOT_ALLOWED -> HttpStatus.FORBIDDEN;
            case INVALID_JUSTIFICATION, INVALID_TOKEN, INVALID_CORRELATION_ID -> HttpStatus.BAD_REQUEST;
            case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
            case TOKEN_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INTEGRITY_FAILURE -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    private static String messageFor(DetokenizationDenialReason reason) {
        return switch (reason) {
            case ROLE_NOT_ALLOWED -> "Acesso negado para o perfil atual.";
            case INVALID_JUSTIFICATION -> "Justificativa obrigatoria, com o tamanho minimo exigido pela politica (padrao: 20 caracteres).";
            case INVALID_TOKEN -> "Token em formato invalido.";
            case INVALID_CORRELATION_ID -> "correlationId deve ser um UUID.";
            case RATE_LIMITED -> "Limite de solicitacoes de destokenizacao atingido; tente mais tarde.";
            case TOKEN_NOT_FOUND -> "Token nao encontrado.";
            case INTEGRITY_FAILURE -> "Nao foi possivel recuperar o valor protegido.";
        };
    }

    private static ResponseEntity.BodyBuilder noStore(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).header("Pragma", "no-cache");
    }
}
