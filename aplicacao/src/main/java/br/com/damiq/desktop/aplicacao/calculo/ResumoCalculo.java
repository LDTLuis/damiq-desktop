package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import java.time.Instant;

/**
 * Linha do histórico de cálculos da barragem.
 *
 * @param calculo identificador do cálculo no motor (ex.: {@code percolacao.piping})
 * @param executadoPor login de quem executou
 * @param temGrafico se há imagem para visualizar e baixar
 */
public record ResumoCalculo(
        long id, String calculo, String titulo, Instant executadoEm, String executadoPor, Severidade status,
        boolean temGrafico) {

    public ResumoCalculo {
        calculo = Validacao.textoObrigatorio(calculo, "cálculo");
        titulo = Validacao.textoObrigatorio(titulo, "título");
        Validacao.obrigatorio(executadoEm, "momento do cálculo");
        executadoPor = Validacao.textoObrigatorio(executadoPor, "quem executou");
        Validacao.obrigatorio(status, "status");
    }
}
