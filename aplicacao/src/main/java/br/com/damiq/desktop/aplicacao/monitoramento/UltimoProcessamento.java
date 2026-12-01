package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.aplicacao.medicao.OrigemLeituras;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import java.time.Instant;

/**
 * Resultado do processamento de leituras mais recente da barragem, como o motor o classificou.
 *
 * @param arquivo nome do arquivo importado; {@code null} na digitação
 * @param nivelResposta nível de resposta do PAE (0 a 3) no processamento
 */
public record UltimoProcessamento(
        Instant executadoEm,
        OrigemLeituras origem,
        String arquivo,
        Severidade statusBarragem,
        Severidade statusDados,
        int nivelResposta) {

    public UltimoProcessamento {
        Validacao.obrigatorio(executadoEm, "momento do processamento");
        Validacao.obrigatorio(origem, "origem das leituras");
        Validacao.obrigatorio(statusBarragem, "status da barragem");
        Validacao.obrigatorio(statusDados, "status dos dados");
        if (nivelResposta < 0 || nivelResposta > 3) {
            throw new IllegalArgumentException("nível de resposta deve estar entre 0 e 3: " + nivelResposta);
        }
    }
}
