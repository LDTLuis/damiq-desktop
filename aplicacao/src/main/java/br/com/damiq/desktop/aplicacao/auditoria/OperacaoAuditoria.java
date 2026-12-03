package br.com.damiq.desktop.aplicacao.auditoria;

/** O que aconteceu com o registro auditado (RF-12). */
public enum OperacaoAuditoria {
    /** Campos alterados. */
    ALTERACAO,
    /** Exclusão lógica ({@code excluido_em} preenchido). */
    EXCLUSAO,
    /** Registro excluído voltou a valer ({@code excluido_em} de volta a vazio), ex.: usuário republicado. */
    RESTAURACAO,
    /** Apagado do banco; só acontece com dados de teste. O registro inteiro fica em "antes". */
    EXCLUSAO_FISICA,
    /** Evento do controle de acesso ({@link EventoAcesso}). */
    ACESSO
}
