package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;

/**
 * Filtros da consulta da auditoria; cada um vazio ({@code null}) não filtra.
 *
 * @param periodo momento da alteração, com as duas pontas incluídas
 * @param tabela só os registros desta tabela (ex.: {@code notificacao})
 * @param registro só este registro (id em texto); faz sentido junto com {@code tabela}
 * @param responsavel só o que este usuário fez
 * @param operacao só esta operação (ex.: {@link OperacaoAuditoria#ACESSO} para ver as entradas)
 * @param limite máximo de linhas devolvidas, das mais recentes para as mais antigas (1 a {@value #LIMITE_MAXIMO})
 */
public record FiltroAuditoria(
        Periodo periodo, String tabela, String registro, UsuarioId responsavel, OperacaoAuditoria operacao,
        int limite) {

    /** Linhas devolvidas quando o limite não é informado. */
    public static final int LIMITE_PADRAO = 500;

    public static final int LIMITE_MAXIMO = 5_000;

    /** Sem filtros: as {@value #LIMITE_PADRAO} alterações mais recentes. */
    public static final FiltroAuditoria TUDO = new FiltroAuditoria(null, null, null, null, null, LIMITE_PADRAO);

    public FiltroAuditoria {
        tabela = vazioComoNulo(tabela);
        registro = vazioComoNulo(registro);
        if (limite < 1 || limite > LIMITE_MAXIMO) {
            throw new IllegalArgumentException("O limite deve ficar entre 1 e " + LIMITE_MAXIMO + ": " + limite);
        }
    }

    public static FiltroAuditoria noPeriodo(Periodo periodo) {
        return new FiltroAuditoria(periodo, null, null, null, null, LIMITE_PADRAO);
    }

    private static String vazioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
