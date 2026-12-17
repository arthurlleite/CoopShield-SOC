package com.coopshield.soc.alert.infrastructure.web;

import com.coopshield.soc.alert.application.AlertNotFoundException;
import com.coopshield.soc.alert.application.ConcurrentAlertUpdateException;
import com.coopshield.soc.alert.domain.IllegalAlertTransitionException;
import com.coopshield.soc.alert.domain.InvalidAlertCommandException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Traducao das excecoes da API de alertas: 400 entrada invalida, 404 alerta
 * inexistente ou id mal formado, 409 transicao ilegal ou alteracao
 * concorrente. Mensagens genericas, sem eco do corpo recebido.
 */
@RestControllerAdvice(assignableTypes = AlertController.class)
public class AlertApiExceptionHandler {

    @ExceptionHandler(AlertNotFoundException.class)
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(IllegalAlertTransitionException.class)
    public ResponseEntity<AlertApiError> illegalTransition(IllegalAlertTransitionException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(AlertApiError.of("illegal_transition", e.getMessage()));
    }

    @ExceptionHandler(ConcurrentAlertUpdateException.class)
    public ResponseEntity<AlertApiError> concurrentUpdate() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(AlertApiError.of("concurrent_update",
                "O alerta foi alterado por outra requisição; recarregue e tente novamente."));
    }

    @ExceptionHandler(InvalidAlertCommandException.class)
    public ResponseEntity<AlertApiError> invalidCommand(InvalidAlertCommandException e) {
        return ResponseEntity.badRequest().body(AlertApiError.of("invalid_request", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AlertApiError> beanValidation(MethodArgumentNotValidException e) {
        List<String> violations = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + " " + fieldError.getDefaultMessage())
                .toList();
        return ResponseEntity.badRequest().body(new AlertApiError("invalid_request",
                "A requisição não passou na validação.", violations));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<AlertApiError> unreadable() {
        return ResponseEntity.badRequest().body(AlertApiError.of("invalid_request",
                "Corpo ou parâmetro da requisição inválido."));
    }
}
