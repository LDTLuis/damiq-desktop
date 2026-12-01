package br.com.damiq.desktop.aplicacao.barragem;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Exclusão lógica de uma barragem: ela deixa de aparecer e de aceitar configurações e medições, mas ela e todos
 * os seus dados continuam gravados para auditoria. Só o administrador da própria barragem pode excluí-la.
 */
public final class ExcluirBarragem {

    private static final Logger LOG = LoggerFactory.getLogger(ExcluirBarragem.class);

    private final RepositorioBarragens barragens;
    private final ControleAcesso controle;

    public ExcluirBarragem(RepositorioBarragens barragens, ControleAcesso controle) {
        this.barragens = Validacao.obrigatorio(barragens, "repositório de barragens");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * @throws AcessoNegadoException se o usuário conectado não for administrador dessa barragem
     * @throws BarragemNaoCadastradaException se a barragem não existir ou já estiver excluída
     */
    public void executar(BarragemId barragem) {
        var administrador = controle.exigir(Permissao.EXCLUIR_BARRAGEM, Validacao.obrigatorio(barragem, "barragem"));
        if (!barragens.excluir(barragem)) {
            throw new BarragemNaoCadastradaException(barragem);
        }
        LOG.warn("Barragem {} excluída (exclusão lógica) por {}", barragem, administrador.login());
    }
}
