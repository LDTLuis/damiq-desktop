package br.com.damiq.desktop.aplicacao.manutencao;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Remove do banco os dados de teste (UAT, RF-13): as barragens de teste e tudo o que pertence a elas. Dados
 * reais nunca são apagados fisicamente; o banco recusa ({@code tg_*_exclusao_fisica}).
 *
 * <p>Exige {@link Permissao#APAGAR_DADOS_TESTE}. A limpeza vale para o aparelho todo, não só para a barragem do
 * administrador: os dados de teste são da instalação (homologação), não de uma barragem real.
 */
public final class LimparDadosTeste {

    private static final Logger LOG = LoggerFactory.getLogger(LimparDadosTeste.class);

    private final RepositorioDadosTeste dados;
    private final ControleAcesso controle;

    public LimparDadosTeste(RepositorioDadosTeste dados, ControleAcesso controle) {
        this.dados = Validacao.obrigatorio(dados, "repositório de dados de teste");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * @return quantos registros foram apagados em cada tabela
     * @throws AcessoNegadoException se o usuário conectado não for administrador
     */
    public Map<String, Integer> executar() {
        var administrador = controle.exigir(Permissao.APAGAR_DADOS_TESTE);
        var apagados = dados.apagarDadosDeTeste();
        var total = apagados.values().stream().mapToInt(Integer::intValue).sum();
        LOG.warn("Dados de teste apagados por {}: {} registros {}", administrador.login(), total, apagados);
        return apagados;
    }
}
