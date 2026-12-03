package br.com.damiq.desktop.aplicacao.manutencao;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Apaga os dados de teste (UAT, RF-13) da barragem do administrador conectado, para refazer a homologação:
 * processamentos, leituras, rejeições, lacunas, alertas, notificações, cálculos e emergências marcados como teste,
 * e a auditoria de teste da barragem (RF-12). Numa barragem real
 * nada é apagado, porque os dados dela nascem com {@code teste = 0}, e o banco recusa a exclusão física deles
 * ({@code tg_*_exclusao_fisica}).
 *
 * <p>A barragem, o cadastro, a configuração e os usuários ficam: vêm da Central, e retirar uma barragem de teste
 * do aparelho é despublicá-la lá.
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
        var barragem = administrador.barragem();
        var apagados = dados.apagarDadosDeTeste(barragem);
        var total = apagados.values().stream().mapToInt(Integer::intValue).sum();
        LOG.warn("Dados de teste da barragem {} apagados por {}: {} registros {}",
                barragem, administrador.login(), total, apagados);
        return apagados;
    }
}
