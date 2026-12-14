package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.sharedkernel.identity.Role;

/**
 * Solicitacao de destokenizacao feita por um usuario autenticado.
 *
 * @param actor         username do solicitante (do token de acesso, nunca do corpo da requisicao)
 * @param role          perfil do solicitante
 * @param token         token a destokenizar
 * @param justification motivo de negocio da consulta (obrigatorio)
 * @param correlationId correlacao opcional com alerta/incidente/investigacao (UUID)
 */
public record DetokenizationCommand(String actor, Role role, String token, String justification, String correlationId) {

    @Override
    public String toString() {
        return "DetokenizationCommand[actor=" + actor + ", role=" + role + "]";
    }
}
