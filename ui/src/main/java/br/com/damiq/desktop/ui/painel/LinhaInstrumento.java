package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Um instrumento na lista do painel, já com os textos da tela.
 *
 * @param situacao severidade mais grave entre o alerta em andamento e a notificação aberta; dá a cor da linha
 * @param situacaoTexto ex.: "Alerta", "Normal (leitura suspeita)"
 */
public record LinhaInstrumento(
        String codigo,
        String tipo,
        String ultimaLeitura,
        String momento,
        Severidade situacao,
        String situacaoTexto,
        boolean leituraSuspeita) {}
