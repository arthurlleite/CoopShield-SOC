package com.coopshield.soc.playbook.domain;

/**
 * Tipo de acao de um passo de playbook. Todos os tipos, exceto
 * {@link #MANUAL_CHECKLIST}, sao acoes automatizadas SIMULADAS: o sistema
 * apenas registra na linha do tempo do incidente e na auditoria o efeito que
 * a acao teria - nenhuma conta, sessao, dispositivo ou sistema real e tocado
 * (ver docs/adr/ADR-017-alertas-incidentes-playbooks.md).
 */
public enum PlaybookActionType {
    BLOCK_ACCOUNT("Bloqueio temporario da conta sintetica"),
    REVOKE_SESSIONS("Revogacao de todas as sessoes e tokens ativos da conta sintetica"),
    FORCE_CREDENTIAL_RESET("Redefinicao obrigatoria de credenciais no proximo acesso"),
    ISOLATE_DEVICE("Isolamento de rede do dispositivo sintetico"),
    REVOKE_PRIVILEGES("Revogacao das permissoes elevadas concedidas"),
    SUSPEND_DATA_EXPORT("Suspensao das exportacoes de dados da conta sintetica"),
    BLOCK_NETWORK_SOURCE("Bloqueio da origem de rede (hash de IP) no perimetro"),
    COLLECT_EVIDENCE("Coleta e preservacao de evidencias com cadeia de custodia"),
    NOTIFY_STAKEHOLDERS("Notificacao das partes interessadas (gestao, DPO, juridico)"),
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
