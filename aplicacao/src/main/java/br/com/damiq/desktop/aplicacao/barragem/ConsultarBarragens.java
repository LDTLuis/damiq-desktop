package br.com.damiq.desktop.aplicacao.barragem;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.CadastroBarragem;
import br.com.damiq.desktop.dominio.usuario.Permissao;

/**
 * A barragem do usuário conectado e o cadastro dela, para a interface. Não há lista de barragens para escolher:
 * cada usuário pertence a uma só, e ela vem da sessão (RF-01).
 */
public final class ConsultarBarragens {

    private final RepositorioBarragens barragens;
    private final ControleAcesso controle;

    public ConsultarBarragens(RepositorioBarragens barragens, ControleAcesso controle) {
        this.barragens = Validacao.obrigatorio(barragens, "repositório de barragens");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Barragem do usuário conectado: o ponto de partida de toda tela.
     *
     * @throws AcessoNegadoException se ninguém estiver conectado ou o perfil não permitir consultar
     * @throws BarragemNaoCadastradaException se a barragem do usuário tiver sido excluída
     */
    public Barragem doUsuario() {
        var barragem = controle.exigir(Permissao.CONSULTAR_DADOS).barragem();
        return barragens.buscar(barragem).orElseThrow(() -> new BarragemNaoCadastradaException(barragem));
    }

    /**
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     * @throws BarragemNaoCadastradaException se a barragem não existir ou não tiver cadastro sincronizado
     */
    public CadastroBarragem cadastro(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_DADOS, Validacao.obrigatorio(barragem, "barragem"));
        return barragens.buscarCadastro(barragem).orElseThrow(() -> new BarragemNaoCadastradaException(barragem));
    }
}
