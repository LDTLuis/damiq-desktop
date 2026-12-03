package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Leitura no gráfico da série.
 *
 * @param momento milissegundos desde 1970 (UTC), o eixo X do gráfico
 * @param severidade do alerta mais grave que cobre esta leitura; {@code OK} se nenhum
 */
public record PontoGrafico(long momento, double valor, Severidade severidade) {

    public boolean emAlerta() {
        return severidade != Severidade.OK;
    }
}
