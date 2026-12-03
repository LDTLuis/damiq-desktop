package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Uma notificação aberta no painel "Requer atenção".
 *
 * @param estado símbolo e severidade, ex.: "◆ Alerta"
 * @param hora última atualização, ex.: "03/12 00:08"
 * @param mensagem texto do motor; com "(N ocorrências)" quando o problema se repetiu
 */
public record LinhaNotificacao(
        Severidade severidade, String estado, String instrumento, String hora, String mensagem) {}
