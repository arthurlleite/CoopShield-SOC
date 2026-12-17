package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.application.AlertNotPromotableException;
import com.coopshield.soc.incident.application.ConcurrentIncidentUpdateException;
import com.coopshield.soc.incident.application.IncidentClosureNotPermittedException;
import com.coopshield.soc.incident.application.IncidentNotFoundException;
import com.coopshield.soc.incident.application.LinkedAlertNotFoundException;
import com.coopshield.soc.incident.application.UnknownPlaybookStepException;
import com.coopshield.soc.incident.domain.IllegalIncidentTransitionException;
import com.coopshield.soc.incident.domain.InvalidIncidentCommandException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Traducao das excecoes da API de incidentes: 400 entrada invalida, 403
 * encerramento de incidente critico sem SOC_MANAGER, 404 incidente/alerta/
 * playbook inexistente ou id mal formado, 409 transicao ilegal, alerta nao
 * promovivel, passo repetido ou alteracao concorrente.
 */
@RestControllerAdvice(assignableTypes = IncidentController.class)
public class IncidentApiExceptionHandler {

    @ExceptionHandler({IncidentNotFoundException.class, LinkedAlertNotFoundException.class,
            UnknownPlaybookStepException.class})
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(IncidentClosureNotPermittedException.class)
    public ResponseEntity<IncidentApiError> closureNotPermitted() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(IncidentApiError.of("closure_requires_manager",
                "Encerrar incidente CRITICAL exige o perfil SOC_MANAGER."));
    }

    @ExceptionHandler({IllegalIncidentTransitionException.class, AlertNotPromotableException.class})
    public ResponseEntity<IncidentApiError> conflict(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(IncidentApiError.of("illegal_transition",
                e.getMessage()));
    }

    @ExceptionHandler(ConcurrentIncidentUpdateException.class)
    public ResponseEntity<IncidentApiError> concurrentUpdate() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(IncidentApiError.of("concurrent_update",
                "O incidente foi alterado por outra requisição; recarregue e tente novamente."));
    }

    @ExceptionHandler(InvalidIncidentCommandException.class)
    public ResponseEntity<IncidentApiError> invalidCommand(InvalidIncidentCommandException e) {
        return ResponseEntity.badRequest().body(IncidentApiError.of("invalid_request", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<IncidentApiError> beanValidation(MethodArgumentNotValidException e) {
        List<String> violations = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + " " + fieldError.getDefaultMessage())
                .toList();
        return ResponseEntity.badRequest().body(new IncidentApiError("invalid_request",
                "A requisição não passou na validação.", violations));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            HandlerMethodValidationException.class})
    public ResponseEntity<IncidentApiError> unreadable() {
        return ResponseEntity.badRequest().body(IncidentApiError.of("invalid_request",
                "Corpo ou parâmetro da requisição inválido."));
    }
}
