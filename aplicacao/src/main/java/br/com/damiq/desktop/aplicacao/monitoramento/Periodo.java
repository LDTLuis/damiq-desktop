package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.dominio.Validacao;
import java.time.Instant;

/** Intervalo de tempo de uma consulta, com as duas pontas incluídas. */
public record Periodo(Instant inicio, Instant fim) {

    public Periodo {
        Validacao.obrigatorio(inicio, "início do período");
        Validacao.obrigatorio(fim, "fim do período");
        if (!fim.isAfter(inicio)) {
            throw new IllegalArgumentException("O fim do período (" + fim + ") deve ser depois do início (" + inicio + ")");
        }
    }
}
