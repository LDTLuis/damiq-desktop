package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.dominio.Validacao;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Uma leitura gravada, para o gráfico do instrumento: o valor na unidade canônica do tipo e as marcações do
 * motor (ex.: leitura suspeita), para o ponto ser destacado.
 */
public record PontoSerie(OffsetDateTime momento, double valor, List<String> flags) {

    public PontoSerie {
        Validacao.obrigatorio(momento, "momento da leitura");
        Validacao.finito(valor, "valor da leitura");
        flags = List.copyOf(Validacao.obrigatorio(flags, "marcações da leitura"));
    }
}
