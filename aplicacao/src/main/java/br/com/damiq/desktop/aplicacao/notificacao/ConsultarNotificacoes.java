package br.com.damiq.desktop.aplicacao.notificacao;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.Comparator;
import java.util.List;

/** Notificações abertas para a interface exibir (RF-06), só da barragem do usuário conectado. */
public final class ConsultarNotificacoes {

    private static final Comparator<Notificacao> MAIS_URGENTES_PRIMEIRO = Comparator
            .comparing(Notificacao::severidade).reversed()
            .thenComparing(Notificacao::atualizadaEm, Comparator.reverseOrder());

    private final RepositorioNotificacoes notificacoes;
    private final ControleAcesso controle;

    public ConsultarNotificacoes(RepositorioNotificacoes notificacoes, ControleAcesso controle) {
        this.notificacoes = Validacao.obrigatorio(notificacoes, "repositório de notificações");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Abertas da barragem, mais graves e mais recentes primeiro.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public List<Notificacao> abertas(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_DADOS, Validacao.obrigatorio(barragem, "barragem"));
        return notificacoes.abertas(barragem).stream().sorted(MAIS_URGENTES_PRIMEIRO).toList();
    }
}
