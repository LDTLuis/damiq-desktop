package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias;
import br.com.damiq.desktop.aplicacao.medicao.RepositorioMedicoes;
import br.com.damiq.desktop.aplicacao.notificacao.Notificacao;
import br.com.damiq.desktop.aplicacao.notificacao.RepositorioNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.instrumento.Instrumento;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Consultas do monitoramento para o dashboard (RF-05): a situação atual da barragem, a série de um instrumento
 * num período e o histórico de alertas. Só leem o que já foi processado; exigem
 * {@link Permissao#CONSULTAR_DADOS} na barragem do usuário conectado.
 */
public final class ConsultarMonitoramento {

    private final RepositorioMonitoramento monitoramento;
    private final RepositorioMedicoes medicoes;
    private final RepositorioNotificacoes notificacoes;
    private final RepositorioEmergencias emergencias;
    private final ControleAcesso controle;

    public ConsultarMonitoramento(
            RepositorioMonitoramento monitoramento,
            RepositorioMedicoes medicoes,
            RepositorioNotificacoes notificacoes,
            RepositorioEmergencias emergencias,
            ControleAcesso controle) {
        this.monitoramento = Validacao.obrigatorio(monitoramento, "repositório de monitoramento");
        this.medicoes = Validacao.obrigatorio(medicoes, "repositório de medições");
        this.notificacoes = Validacao.obrigatorio(notificacoes, "repositório de notificações");
        this.emergencias = Validacao.obrigatorio(emergencias, "repositório de emergências");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Situação atual: último processamento, emergência do PAE em andamento, estado de cada instrumento (última
     * leitura, alerta em andamento, notificação aberta) e quantas notificações abertas há de cada severidade.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public SituacaoBarragem situacao(BarragemId barragem) {
        exigirAcesso(barragem);
        var emAndamento = monitoramento.alertasEmAndamento(barragem).stream()
                .collect(Collectors.groupingBy(Alerta::instrumento));
        var abertas = notificacoes.abertas(barragem);
        var abertasPorInstrumento = abertas.stream().collect(Collectors.groupingBy(Notificacao::instrumento));

        var instrumentos = medicoes.ultimas(barragem, 1).stream()
                .sorted(Comparator.comparing(m -> m.instrumento().valor()))
                .map(ultima -> {
                    var alertas = emAndamento.getOrDefault(ultima.instrumento(), List.of());
                    var notificadas = abertasPorInstrumento.getOrDefault(ultima.instrumento(), List.of());
                    return new EstadoInstrumento(
                            new Instrumento(ultima.instrumento(), ultima.tipo()),
                            ultima,
                            Severidade.maisGrave(alertas.stream().map(Alerta::severidade).toList()),
                            alertas.stream().anyMatch(Alerta::leituraSuspeita),
                            Severidade.maisGrave(notificadas.stream().map(Notificacao::severidade).toList()));
                })
                .toList();

        var porSeveridade = new EnumMap<Severidade, Integer>(Severidade.class);
        abertas.forEach(n -> porSeveridade.merge(n.severidade(), 1, Integer::sum));
        return new SituacaoBarragem(barragem, monitoramento.ultimoProcessamento(barragem).orElse(null),
                emergencias.aberta(barragem).orElse(null), instrumentos, porSeveridade);
    }

    /**
     * Leituras, lacunas e alertas de um instrumento no período, para o gráfico.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     * @throws IllegalArgumentException se o instrumento não tiver nenhuma leitura gravada na barragem
     */
    public SerieInstrumento serie(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo) {
        exigirAcesso(barragem);
        Validacao.obrigatorio(instrumento, "instrumento");
        Validacao.obrigatorio(periodo, "período");
        var tipo = monitoramento.tipo(barragem, instrumento).orElseThrow(() -> new IllegalArgumentException(
                "O instrumento " + instrumento + " não tem leituras na barragem " + barragem));
        return new SerieInstrumento(
                new Instrumento(instrumento, tipo),
                periodo,
                monitoramento.pontos(barragem, instrumento, periodo),
                monitoramento.lacunas(barragem, instrumento, periodo),
                monitoramento.alertas(barragem, instrumento, periodo));
    }

    /**
     * Episódios de alerta de todos os instrumentos no período, do mais recente ao mais antigo, para o histórico.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public List<Alerta> alertas(BarragemId barragem, Periodo periodo) {
        exigirAcesso(barragem);
        Validacao.obrigatorio(periodo, "período");
        return monitoramento.alertas(barragem, null, periodo).reversed();
    }

    private void exigirAcesso(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_DADOS, Validacao.obrigatorio(barragem, "barragem"));
    }
}
