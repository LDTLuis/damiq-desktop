package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.time.Instant;
import java.util.List;

/**
 * Uma linha da auditoria (RF-12): o que mudou em um registro, quem mudou e quando, ou um evento de acesso.
 *
 * @param barragem barragem do registro; vazia na tentativa de entrada com login desconhecido
 * @param tabela tabela do registro (ex.: {@code notificacao}); {@code usuario} nos eventos de acesso
 * @param registro id do registro na tabela, em texto; vazio na tentativa com login desconhecido
 * @param evento só quando {@code operacao} é {@link OperacaoAuditoria#ACESSO}
 * @param alteracoes campos que mudaram; na exclusão física, todos (com o valor em "antes"); vazia nos eventos de
 *     acesso
 * @param login login digitado, nos eventos de acesso
 * @param responsavel login de quem fez a alteração ("sistema" para as tarefas automáticas e para o que acontece
 *     sem ninguém conectado, como uma senha errada)
 * @param nomeResponsavel nome de quem fez a alteração
 * @param teste se é auditoria de dados de teste (apagada na limpeza dos dados de teste)
 */
public record RegistroAuditoria(
        long id,
        Instant momento,
        BarragemId barragem,
        String tabela,
        String registro,
        OperacaoAuditoria operacao,
        EventoAcesso evento,
        List<AlteracaoCampo> alteracoes,
        String login,
        String responsavel,
        String nomeResponsavel,
        boolean teste) {

    public RegistroAuditoria {
        Validacao.obrigatorio(momento, "momento");
        Validacao.textoObrigatorio(tabela, "tabela");
        Validacao.obrigatorio(operacao, "operação");
        if ((operacao == OperacaoAuditoria.ACESSO) != (evento != null)) {
            throw new IllegalArgumentException("O evento de acesso só existe (e é obrigatório) na operação ACESSO");
        }
        alteracoes = alteracoes == null ? List.of() : List.copyOf(alteracoes);
    }
}
