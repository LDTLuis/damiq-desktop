package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.dominio.alerta.Severidade;

/**
 * Um cálculo recente em "Últimos cálculos".
 *
 * @param estado símbolo e resultado do critério, ex.: "● Normal"
 * @param quem quem executou
 */
public record LinhaCalculo(String momento, String titulo, Severidade status, String estado, String quem) {}
