package br.com.damiq.desktop.dominio.usuario;

/**
 * O que um usuário pode fazer na barragem dele (RF-01). Cada perfil tem as suas ({@link Perfil#permite}); as
 * {@linkplain #liberavel() liberáveis} também podem ser dadas a um usuário de outro perfil, no cadastro dele na
 * Central. Novas permissões entram com os casos de uso que as exigem (relatórios, emergência, cópia de segurança).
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
     * Executar cálculos de engenharia (RF-04). Padrão do engenheiro; o administrador pode liberar para
     * administradores e técnicos de campo da barragem.
     */
    EXECUTAR_CALCULOS;

    /** Se o administrador pode dar esta permissão a um usuário cujo perfil não a tem. */
    public boolean liberavel() {
        return this == EXECUTAR_CALCULOS;
    }
}
