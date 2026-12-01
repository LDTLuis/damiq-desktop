package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.instrumento.Instrumento;
import br.com.damiq.desktop.dominio.medicao.Lacuna;
import java.util.List;

/**
 * Histórico de um instrumento num período (RF-05): as leituras em ordem cronológica, as lacunas e os episódios
 * de alerta que tocam o período, para o gráfico do dashboard.
 *
 * @param pontos leituras do período, da mais antiga à mais nova; unidade em {@code instrumento.tipo()}
 * @param lacunas intervalos sem leitura que se sobrepõem ao período, do mais antigo ao mais novo
 * @param alertas episódios de alerta que se sobrepõem ao período, do mais antigo ao mais novo
 */
public record SerieInstrumento(
        Instrumento instrumento, Periodo periodo, List<PontoSerie> pontos, List<Lacuna> lacunas, List<Alerta> alertas) {

    public SerieInstrumento {
        Validacao.obrigatorio(instrumento, "instrumento");
        Validacao.obrigatorio(periodo, "período");
        pontos = List.copyOf(Validacao.obrigatorio(pontos, "leituras"));
        lacunas = List.copyOf(Validacao.obrigatorio(lacunas, "lacunas"));
        alertas = List.copyOf(Validacao.obrigatorio(alertas, "alertas"));
    }
}
