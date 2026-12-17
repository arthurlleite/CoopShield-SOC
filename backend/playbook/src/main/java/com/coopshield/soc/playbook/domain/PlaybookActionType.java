package com.coopshield.soc.playbook.domain;

/**
 * Tipo de acao de um passo de playbook. Todos os tipos, exceto
 * {@link #MANUAL_CHECKLIST}, sao acoes automatizadas SIMULADAS: o sistema
 * apenas registra na linha do tempo do incidente e na auditoria o efeito que
 * a acao teria - nenhuma conta, sessao, dispositivo ou sistema real e tocado
 * (ver docs/adr/ADR-017-alertas-incidentes-playbooks.md).
 */
public enum PlaybookActionType {
    BLOCK_ACCOUNT("Bloqueio temporário da conta sintética"),
    REVOKE_SESSIONS("Revogação de todas as sessões e tokens ativos da conta sintética"),
    FORCE_CREDENTIAL_RESET("Redefinição obrigatória de credenciais no próximo acesso"),
    ISOLATE_DEVICE("Isolamento de rede do dispositivo sintético"),
    REVOKE_PRIVILEGES("Revogação das permissões elevadas concedidas"),
    SUSPEND_DATA_EXPORT("Suspensão das exportações de dados da conta sintética"),
    BLOCK_NETWORK_SOURCE("Bloqueio da origem de rede (hash de IP) no perímetro"),
    COLLECT_EVIDENCE("Coleta e preservação de evidências com cadeia de custódia"),
    NOTIFY_STAKEHOLDERS("Notificação das partes interessadas (gestão, DPO, jurídico)"),
    MANUAL_CHECKLIST(null);

    private final String simulatedEffect;

    PlaybookActionType(String simulatedEffect) {
        this.simulatedEffect = simulatedEffect;
    }

    /** {@code true} para acoes automatizadas simuladas; {@code false} para itens de checklist manual. */
    public boolean automated() {
        return simulatedEffect != null;
    }

    /** Descricao do efeito que a acao simulada teria; {@code null} para checklist manual. */
    public String simulatedEffect() {
        return simulatedEffect;
    }
}
