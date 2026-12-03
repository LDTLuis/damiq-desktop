package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Linha horizontal de um limite ultrapassado no período (vem dos alertas de limite do motor).
 *
 * @param rotulo ex.: "Limite de alerta: 215,82 kPa"
 */
public record LimiteGrafico(String rotulo, double valor, Severidade severidade) {}
