package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo;
import br.com.damiq.desktop.aplicacao.importacao.ResultadoImportacao;
import br.com.damiq.desktop.aplicacao.monitoramento.EstadoInstrumento;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.monitoramento.SerieInstrumento;
import br.com.damiq.desktop.aplicacao.monitoramento.SituacaoBarragem;
import br.com.damiq.desktop.aplicacao.notificacao.Notificacao;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.alerta.TipoAlerta;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Estado da Visão geral (RF-09): faixa de situação da barragem, instrumentos, série do instrumento escolhido,
 * últimos cálculos, notificações abertas ("Requer atenção") e importação de leituras. Recebe os resultados dos
 * casos de uso e os transforma nos textos e listas da tela.
 */
public final class PainelModelo {

    /** Períodos oferecidos para a série, em dias. */
    public static final List<Integer> PERIODOS_DIAS = List.of(7, 30, 90);
    public static final int PERIODO_PADRAO_DIAS = 30;
    /** Quantos cálculos recentes a Visão geral mostra. */
    public static final int ULTIMOS_CALCULOS = 5;

    private final Formatos formatos;

    private final ObjectProperty<Integer> nivelPae = new SimpleObjectProperty<>();
    private final StringProperty nivelResposta = new SimpleStringProperty("");
    private final StringProperty estadoBarragem = new SimpleStringProperty("");
    private final StringProperty estadoBarragemEstilo = new SimpleStringProperty("estado-sem");
    private final StringProperty estadoDados = new SimpleStringProperty("");
    private final StringProperty ultimoProcessamento = new SimpleStringProperty("");
    private final StringProperty origemProcessamento = new SimpleStringProperty("");
    private final StringProperty emergencia = new SimpleStringProperty("");
    private final IntegerProperty notificacoesCriticas = new SimpleIntegerProperty();
    private final IntegerProperty notificacoesAlerta = new SimpleIntegerProperty();
    private final IntegerProperty notificacoesAviso = new SimpleIntegerProperty();
    private final ObservableList<LinhaInstrumento> instrumentos = FXCollections.observableArrayList();
    private final StringProperty resumoInstrumentos = new SimpleStringProperty("");

    private final ObjectProperty<Integer> periodoDias = new SimpleObjectProperty<>(PERIODO_PADRAO_DIAS);
    private final StringProperty tituloSerie = new SimpleStringProperty("Escolha um instrumento");
    private final StringProperty resumoSerie = new SimpleStringProperty("");
    private final ObjectProperty<Periodo> periodoSerie = new SimpleObjectProperty<>();
    private final StringProperty unidadeSerie = new SimpleStringProperty("");
    private final ObservableList<PontoGrafico> pontos = FXCollections.observableArrayList();
    private final ObservableList<LimiteGrafico> limites = FXCollections.observableArrayList();

    private final ObservableList<LinhaCalculo> calculos = FXCollections.observableArrayList();
    private final ObservableList<LinhaNotificacao> notificacoes = FXCollections.observableArrayList();
    private final BooleanProperty atencaoAberta = new SimpleBooleanProperty(true);

    private final BooleanProperty podeImportar = new SimpleBooleanProperty(false);
    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final StringProperty statusOperacao = new SimpleStringProperty("");

    public PainelModelo(Formatos formatos) {
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
    }

    /** Preenche a faixa de situação e a tabela de instrumentos com a situação atual da barragem. */
    public void aplicarSituacao(SituacaoBarragem situacao) {
        var processamento = situacao.ultimoProcessamentoOpcional();
        if (processamento.isPresent()) {
            var ultimo = processamento.get();
            nivelPae.set(ultimo.nivelResposta());
            nivelResposta.set(formatos.nivelResposta(ultimo.nivelResposta()));
            estadoDados.set("dados: " + formatos.estado(ultimo.statusDados()).toLowerCase(Locale.ROOT));
            ultimoProcessamento.set(formatos.dataHora(ultimo.executadoEm()));
            origemProcessamento.set(ultimo.arquivo() == null || ultimo.arquivo().isBlank()
                    ? "leituras digitadas"
                    : ultimo.arquivo());
        } else {
            nivelPae.set(null);
            nivelResposta.set("Sem processamento");
            estadoDados.set("nenhuma leitura processada");
            ultimoProcessamento.set("—");
            origemProcessamento.set("importe um arquivo de leituras");
        }

        if (processamento.isEmpty() && situacao.instrumentos().isEmpty()) {
            estadoBarragem.set("– Sem dados");
            estadoBarragemEstilo.set("estado-sem");
        } else {
            var geral = situacao.severidadeGeral();
            estadoBarragem.set(formatos.estado(geral));
            estadoBarragemEstilo.set(estilo(geral));
        }

        var abertas = situacao.notificacoesAbertas();
        notificacoesCriticas.set(abertas.getOrDefault(Severidade.CRITICO, 0));
        notificacoesAlerta.set(abertas.getOrDefault(Severidade.ALERTA, 0));
        notificacoesAviso.set(abertas.getOrDefault(Severidade.AVISO, 0));

        emergencia.set(situacao.emergenciaAbertaOpcional()
                .map(e -> "Emergência aberta: " + e.nivel().rotulo() + " desde " + formatos.dataHora(e.iniciadaEm())
                        + " — " + e.descricao())
                .orElse(""));

        instrumentos.setAll(situacao.instrumentos().stream().map(this::linha).toList());
        resumoInstrumentos.set(instrumentos.isEmpty()
                ? "nenhum instrumento com leitura"
                : quantidade(instrumentos.size(), "com leitura", "com leitura") + " · ordenados por código");
    }

    private LinhaInstrumento linha(EstadoInstrumento estado) {
        var leitura = estado.ultimaLeitura();
        var situacao = Severidade.maisGrave(List.of(estado.severidadeAtual(), estado.notificacaoAberta()));
        var texto = formatos.estado(situacao) + (estado.leituraSuspeita() ? " · leitura suspeita" : "");
        return new LinhaInstrumento(
                estado.instrumento().codigo().valor(),
                formatos.tipoMedicao(estado.instrumento().tipo()),
                formatos.numero(leitura.valor()),
                leitura.unidade(),
                formatos.dataHora(leitura.momento()),
                situacao,
                texto,
                estado.leituraSuspeita());
    }

    /** Notificações abertas, as mais graves primeiro e, entre iguais, as mais recentes. */
    public void aplicarNotificacoes(List<Notificacao> abertas) {
        notificacoes.setAll(abertas.stream()
                .sorted(Comparator.comparing(Notificacao::severidade).reversed()
                        .thenComparing(Notificacao::atualizadaEm, Comparator.reverseOrder()))
                .map(n -> new LinhaNotificacao(
                        n.severidade(),
                        formatos.estado(n.severidade()),
                        n.instrumento().valor(),
                        formatos.dataHoraCurta(n.atualizadaEm()),
                        n.ocorrencias() > 1 ? n.mensagem() + " (" + n.ocorrencias() + " ocorrências)" : n.mensagem()))
                .toList());
    }

    /** Os {@value #ULTIMOS_CALCULOS} cálculos mais recentes da barragem. */
    public void aplicarCalculos(List<ResumoCalculo> registrados) {
        calculos.setAll(registrados.stream()
                .sorted(Comparator.comparing(ResumoCalculo::executadoEm).reversed())
                .limit(ULTIMOS_CALCULOS)
                .map(c -> new LinhaCalculo(
                        formatos.dataHora(c.executadoEm()), c.titulo(), c.status(), formatos.estado(c.status()),
                        c.executadoPor()))
                .toList());
    }

    /** Recolhe ou abre o painel "Requer atenção". */
    public void alternarAtencao() {
        atencaoAberta.set(!atencaoAberta.get());
    }

    /** Período da série: os últimos {@code periodoDias} dias até {@code agora}. */
    public Periodo periodo(Instant agora) {
        return new Periodo(agora.minus(Duration.ofDays(periodoDias.get())), agora);
    }

    /** Preenche o gráfico: leituras (com a severidade do alerta que as cobre) e os limites ultrapassados. */
    public void aplicarSerie(SerieInstrumento serie) {
        var codigo = serie.instrumento().codigo().valor();
        var unidade = serie.instrumento().tipo().unidadeCanonica();
        tituloSerie.set(codigo + " · " + formatos.tipoMedicao(serie.instrumento().tipo()).toLowerCase(Locale.ROOT));
        unidadeSerie.set(unidade);
        periodoSerie.set(serie.periodo());

        pontos.setAll(serie.pontos().stream()
                .map(p -> new PontoGrafico(
                        p.momento().toInstant().toEpochMilli(), p.valor(), severidadeEm(p.momento().toInstant(), serie.alertas())))
                .toList());
        limites.setAll(limitesDe(serie.alertas()));

        var emAlerta = pontos.stream().filter(PontoGrafico::emAlerta).count();
        resumoSerie.set(serie.pontos().isEmpty()
                ? "Sem leituras nos últimos " + periodoDias.get() + " dias"
                : quantidade(serie.pontos().size(), "leitura", "leituras") + " · "
                        + quantidade(serie.alertas().size(), "alerta", "alertas") + " · "
                        + quantidade((int) emAlerta, "leitura em alerta", "leituras em alerta") + " · "
                        + quantidade(serie.lacunas().size(), "lacuna", "lacunas"));
    }

    /** Limpa o gráfico (nenhum instrumento escolhido ou barragem sem leituras). */
    public void limparSerie() {
        tituloSerie.set("Escolha um instrumento");
        resumoSerie.set("");
        unidadeSerie.set("");
        periodoSerie.set(null);
        pontos.clear();
        limites.clear();
    }

    private static Severidade severidadeEm(Instant momento, List<Alerta> alertas) {
        return Severidade.maisGrave(alertas.stream()
                .filter(a -> !momento.isBefore(a.inicio().toInstant()) && !momento.isAfter(a.fim().toInstant()))
                .map(Alerta::severidade)
                .toList());
    }

    /** Um limite por valor; se o mesmo valor aparece em vários alertas, fica a severidade mais grave. */
    private List<LimiteGrafico> limitesDe(List<Alerta> alertas) {
        var porValor = new LinkedHashMap<Double, Alerta>();
        alertas.stream()
                .filter(a -> a.tipo() == TipoAlerta.LIMITE && a.limite() != null)
                .forEach(a -> porValor.merge(a.limite(), a, (atual, novo) ->
                        novo.severidade().maisGraveQue(atual.severidade()) ? novo : atual));
        return porValor.values().stream()
                .sorted(Comparator.comparing(Alerta::limite))
                .map(a -> new LimiteGrafico(
                        "Limite de " + formatos.severidade(a.severidade()).toLowerCase(Locale.ROOT) + ": "
                                + formatos.valor(a.limite(), a.unidade()),
                        a.limite(),
                        a.severidade()))
                .toList();
    }

    /** MSG-15 e MSG-16 do catálogo, mais os alertas gerados pela importação. */
    public ResumoImportacao resumo(ResultadoImportacao resultado) {
        var processamento = resultado.processamento();
        int gravadas = processamento.gravadas().size();
        int repetidas = processamento.jaRegistradas().size();
        int recusadas = resultado.rejeicoes().size();
        var texto = "Importação concluída: " + quantidade(gravadas, "leitura gravada", "leituras gravadas") + ", "
                + quantidade(recusadas, "recusada", "recusadas") + " e "
                + quantidade(repetidas, "já registrada", "já registradas");
        var recusas = resultado.rejeicoes().stream()
                .map(r -> "Linha " + r.linha() + " — " + r.rejeicao().mensagem())
                .toList();
        var alertas = new ArrayList<String>();
        processamento.alertas().forEach(a ->
                alertas.add("• " + formatos.severidade(a.severidade()) + " — " + a.instrumento().valor() + ": " + a.mensagem()));
        var textoAlertas = alertas.isEmpty() ? "" : "Alertas gerados:\n" + String.join("\n", alertas);
        return new ResumoImportacao(resultado.arquivo(), gravadas, repetidas, recusadas, texto, recusas, textoAlertas);
    }

    /** Classe CSS da severidade, ex.: "estado-alerta". */
    public static String estilo(Severidade severidade) {
        return "estado-" + severidade.name().toLowerCase(Locale.ROOT);
    }

    private static String quantidade(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    public void iniciarOperacao(String texto) {
        statusOperacao.set(texto);
        ocupado.set(true);
    }

    public void concluirOperacao() {
        statusOperacao.set("");
        ocupado.set(false);
    }

    /** Nível do PAE do último processamento (0 a 3), ou nulo sem processamento. */
    public ObjectProperty<Integer> nivelPaeProperty() {
        return nivelPae;
    }

    public StringProperty nivelRespostaProperty() {
        return nivelResposta;
    }

    /** Ex.: "◆ Alerta"; "– Sem dados" antes da primeira importação. */
    public StringProperty estadoBarragemProperty() {
        return estadoBarragem;
    }

    /** Classe CSS do estado da barragem: "estado-ok" a "estado-critico", ou "estado-sem". */
    public StringProperty estadoBarragemEstiloProperty() {
        return estadoBarragemEstilo;
    }

    /** Ex.: "dados: ▲ aviso". */
    public StringProperty estadoDadosProperty() {
        return estadoDados;
    }

    public StringProperty ultimoProcessamentoProperty() {
        return ultimoProcessamento;
    }

    /** Arquivo do último processamento. */
    public StringProperty origemProcessamentoProperty() {
        return origemProcessamento;
    }

    /** Vazio se não há emergência aberta. */
    public StringProperty emergenciaProperty() {
        return emergencia;
    }

    public IntegerProperty notificacoesCriticasProperty() {
        return notificacoesCriticas;
    }

    public IntegerProperty notificacoesAlertaProperty() {
        return notificacoesAlerta;
    }

    public IntegerProperty notificacoesAvisoProperty() {
        return notificacoesAviso;
    }

    public int totalNotificacoes() {
        return notificacoesCriticas.get() + notificacoesAlerta.get() + notificacoesAviso.get();
    }

    public ObservableList<LinhaInstrumento> instrumentos() {
        return instrumentos;
    }

    public StringProperty resumoInstrumentosProperty() {
        return resumoInstrumentos;
    }

    public ObjectProperty<Integer> periodoDiasProperty() {
        return periodoDias;
    }

    public StringProperty tituloSerieProperty() {
        return tituloSerie;
    }

    public StringProperty resumoSerieProperty() {
        return resumoSerie;
    }

    public ObjectProperty<Periodo> periodoSerieProperty() {
        return periodoSerie;
    }

    public StringProperty unidadeSerieProperty() {
        return unidadeSerie;
    }

    public ObservableList<PontoGrafico> pontos() {
        return pontos;
    }

    public ObservableList<LimiteGrafico> limites() {
        return limites;
    }

    public ObservableList<LinhaCalculo> calculos() {
        return calculos;
    }

    public ObservableList<LinhaNotificacao> notificacoes() {
        return notificacoes;
    }

    public BooleanProperty atencaoAbertaProperty() {
        return atencaoAberta;
    }

    public BooleanProperty podeImportarProperty() {
        return podeImportar;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    public StringProperty statusOperacaoProperty() {
        return statusOperacao;
    }
}
