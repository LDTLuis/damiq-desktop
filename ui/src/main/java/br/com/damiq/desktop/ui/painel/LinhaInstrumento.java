package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Um instrumento na tabela da Visão geral, já com os textos da tela.
 *
 * @param valor última leitura sem a unidade, ex.: "225,55"
 * @param situacao severidade mais grave entre o alerta em andamento e a notificação aberta; dá a cor do estado
 * @param estado símbolo e texto, ex.: "◆ Alerta", "● Normal · leitura suspeita"
 */
public record LinhaInstrumento(
        String codigo,
        String tipo,
        String valor,
        String unidade,
        String momento,
        Severidade situacao,
        String estado,
        boolean leituraSuspeita) {}
