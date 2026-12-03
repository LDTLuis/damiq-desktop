package br.com.damiq.desktop.dominio.usuario;

/**
 * O que um usuário pode fazer na barragem dele (RF-01). Cada perfil tem as suas por padrão ({@link
 * Perfil#permite}); no cadastro de um usuário, a Central pode retirar qualquer permissão padrão e dar as
 * {@linkplain #liberavel() liberáveis} a quem o perfil não as dá ({@link PermissoesIndividuais}). Novas permissões entram com os casos de uso que as exigem (relatórios, emergência, cópia de segurança).
 */
public enum Permissao {
    /** Consultar leituras, alertas, notificações, cadastro da barragem e quem acionar no PAE. */
    CONSULTAR_DADOS,
    /** Digitar ou importar leituras (UC-03, UC-04). */
    REGISTRAR_LEITURAS,
    /** Reconhecer notificações de alerta (UC-06). */
    RECONHECER_NOTIFICACOES,
    /** Desbloquear usuários da barragem bloqueados por tentativas de acesso malsucedidas. */
    DESBLOQUEAR_USUARIOS,
    /** Apagar os dados de teste (UC-14). */
    APAGAR_DADOS_TESTE,
    /** Excluir (logicamente) a cópia da barragem neste aparelho; o cadastro em si é feito na Central. */
    EXCLUIR_BARRAGEM,
    /**
     * Executar cálculos de engenharia (RF-04). Padrão do engenheiro e do administrador; pode ser liberada para
     * técnicos de campo.
     */
    EXECUTAR_CALCULOS,
    /** Declarar uma emergência do PAE, mudar o nível dela e encerrá-la (RF-06/RF-08). Padrão do engenheiro. */
    GERIR_EMERGENCIA,
    /**
     * Registrar que um contato do PAE foi acionado numa emergência e a confirmação de recebimento. Padrão dos três
     * perfis: quem faz as ligações pode ser o técnico em campo.
     */
    REGISTRAR_ACIONAMENTOS,
    /**
     * Consultar a auditoria da barragem: alterações, exclusões e eventos de acesso (RF-12). Padrão do administrador;
     * pode ser liberada para engenheiros, nunca para técnicos de campo.
     */
    CONSULTAR_AUDITORIA;

    /** Se a Central pode dar esta permissão a algum usuário cujo perfil não a tem. */
    public boolean liberavel() {
        return this == EXECUTAR_CALCULOS || this == CONSULTAR_AUDITORIA;
    }

    /**
     * Se a Central pode dar esta permissão a um usuário deste perfil que não a tem por padrão: {@link
     * #EXECUTAR_CALCULOS} a qualquer perfil (na prática, ao técnico de campo); {@link #CONSULTAR_AUDITORIA} só ao
     * engenheiro.
     */
    public boolean liberavelPara(Perfil perfil) {
        return switch (this) {
            case EXECUTAR_CALCULOS -> true;
            case CONSULTAR_AUDITORIA -> perfil == Perfil.ENGENHEIRO || perfil == Perfil.ADMINISTRADOR;
            default -> false;
        };
    }
}
