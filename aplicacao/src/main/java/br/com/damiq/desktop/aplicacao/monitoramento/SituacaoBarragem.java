package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.aplicacao.emergencia.Emergencia;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Situação atual da barragem para a tela inicial (RF-05/RF-09): o último processamento, o estado de cada
 * instrumento e as notificações abertas.
 *
 * @param ultimoProcessamento {@code null} enquanto nenhuma leitura foi processada
 * @param emergenciaAberta a emergência do PAE em andamento na barragem; {@code null} se não houver
 * @param instrumentos instrumentos com alguma leitura gravada, pelo código
 * @param notificacoesAbertas quantas notificações abertas há de cada severidade (só as que têm alguma)
 */
public record SituacaoBarragem(
        BarragemId barragem,
        UltimoProcessamento ultimoProcessamento,
        Emergencia emergenciaAberta,
        List<EstadoInstrumento> instrumentos,
        Map<Severidade, Integer> notificacoesAbertas) {

    public SituacaoBarragem {
        Validacao.obrigatorio(barragem, "barragem");
        instrumentos = List.copyOf(Validacao.obrigatorio(instrumentos, "instrumentos"));
        notificacoesAbertas = Map.copyOf(Validacao.obrigatorio(notificacoesAbertas, "notificações abertas"));
    }

    public Optional<Emergencia> emergenciaAbertaOpcional() {
        return Optional.ofNullable(emergenciaAberta);
    }

    public Optional<UltimoProcessamento> ultimoProcessamentoOpcional() {
        return Optional.ofNullable(ultimoProcessamento);
    }

    /** A situação mais grave entre os alertas em andamento e as notificações abertas. */
    public Severidade severidadeGeral() {
        var severidades = new ArrayList<>(notificacoesAbertas.keySet());
        instrumentos.forEach(i -> severidades.add(i.severidadeAtual()));
        return Severidade.maisGrave(severidades);
    }
}
