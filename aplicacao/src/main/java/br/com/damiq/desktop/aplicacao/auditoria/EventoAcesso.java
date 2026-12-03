package br.com.damiq.desktop.aplicacao.auditoria;

/** Eventos do controle de acesso gravados na auditoria (RF-01, RF-12). */
public enum EventoAcesso {
    /** Entrada bem-sucedida. */
    ENTRADA,
    /** Senha errada para um login existente (soma uma tentativa). */
    SENHA_INCORRETA,
    /** Tentativa com um login que não existe neste aparelho; fica sem usuário e sem barragem, com o login digitado. */
    LOGIN_DESCONHECIDO,
    /** Tentativa de entrar com um usuário que já estava bloqueado. */
    USUARIO_BLOQUEADO,
    /** O usuário foi bloqueado ao atingir o limite de tentativas malsucedidas. */
    BLOQUEIO,
    /** Senha certa, mas a barragem do usuário não está mais cadastrada no aparelho. */
    BARRAGEM_INDISPONIVEL,
    /** O administrador desbloqueou o usuário neste aparelho. */
    DESBLOQUEIO,
    /** O usuário trocou a própria senha (a senha nunca é gravada). */
    TROCA_SENHA
}
