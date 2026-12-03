package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.aplicacao.importacao.ImportarMedicoes;
import br.com.damiq.desktop.aplicacao.monitoramento.ConsultarMonitoramento;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.ui.comum.Avisos;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

/**
 * Painel de monitoramento (UC-03, UC-09, RF-09): situação da barragem do usuário, instrumentos com a última
 * leitura, série do instrumento escolhido e importação de leituras.
 */
public final class PainelControlador {

    private final ConsultarMonitoramento monitoramento;
    private final ImportarMedicoes importarMedicoes;
    private final Sessao sessao;
    private final Navegador navegador;
    private final SegundoPlano segundoPlano;
    private final Mensagens mensagens;
    private final Formatos formatos;
    private final Clock relogio;
    private final PainelModelo modelo;

    @FXML
    private Label rotuloNivel;

    @FXML
    private Label rotuloSituacao;

    @FXML
    private Label rotuloProcessamento;

    @FXML
    private Label rotuloCriticas;

    @FXML
    private Label rotuloAlertas;

    @FXML
    private Label rotuloAvisos;

    @FXML
    private Label faixaEmergencia;

    @FXML
    private Button botaoImportar;

    @FXML
    private ProgressIndicator indicador;

    @FXML
    private Label rotuloStatus;

    @FXML
    private TableView<LinhaInstrumento> tabelaInstrumentos;

    @FXML
    private TableColumn<LinhaInstrumento, String> colunaInstrumento;

    @FXML
    private TableColumn<LinhaInstrumento, String> colunaTipo;

    @FXML
    private TableColumn<LinhaInstrumento, String> colunaLeitura;

    @FXML
    private TableColumn<LinhaInstrumento, String> colunaMomento;

    @FXML
    private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaSituacao;

    @FXML
    private Label rotuloTituloSerie;

    @FXML
    private Label rotuloResumoSerie;

    @FXML
    private ComboBox<Integer> seletorPeriodo;

    @FXML
    private LineChart<Number, Number> grafico;

    @FXML
    private NumberAxis eixoTempo;

    @FXML
    private NumberAxis eixoValor;

    @FXML
    private Label legendaLimites;

    public PainelControlador(
            ConsultarMonitoramento monitoramento,
            ImportarMedicoes importarMedicoes,
            Sessao sessao,
            Navegador navegador,
            SegundoPlano segundoPlano,
            Mensagens mensagens,
            Formatos formatos,
            Clock relogio) {
        this.monitoramento = Validacao.obrigatorio(monitoramento, "consultar monitoramento");
        this.importarMedicoes = Validacao.obrigatorio(importarMedicoes, "importar medições");
        this.sessao = Validacao.obrigatorio(sessao, "sessão");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.segundoPlano = Validacao.obrigatorio(segundoPlano, "segundo plano");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
        this.modelo = new PainelModelo(formatos);
    }

    @FXML
    private void initialize() {
        ligarTopo();
        ligarTabela();
        ligarGrafico();
        desenharGrafico();
        modelo.podeImportarProperty().set(
                sessao.usuario().map(u -> u.permite(Permissao.REGISTRAR_LEITURAS)).orElse(false));
        botaoImportar.visibleProperty().bind(modelo.podeImportarProperty());
        botaoImportar.managedProperty().bind(botaoImportar.visibleProperty());
        botaoImportar.disableProperty().bind(modelo.ocupadoProperty());
        indicador.visibleProperty().bind(modelo.ocupadoProperty());
        rotuloStatus.textProperty().bind(modelo.statusOperacaoProperty());
        recarregar();
    }

    private void ligarTopo() {
        rotuloNivel.textProperty().bind(modelo.nivelRespostaProperty());
        trocarEstilo(rotuloNivel, modelo.nivelRespostaEstiloProperty().get(), "nivel-");
        modelo.nivelRespostaEstiloProperty().addListener((obs, antes, agora) -> trocarEstilo(rotuloNivel, agora, "nivel-"));
        rotuloSituacao.textProperty().bind(modelo.situacaoGeralProperty());
        trocarEstilo(rotuloSituacao, modelo.situacaoGeralEstiloProperty().get(), "severidade-");
        modelo.situacaoGeralEstiloProperty().addListener(
                (obs, antes, agora) -> trocarEstilo(rotuloSituacao, agora, "severidade-"));
        rotuloProcessamento.textProperty().bind(modelo.ultimoProcessamentoProperty());
        rotuloCriticas.textProperty().bind(modelo.notificacoesCriticasProperty().asString());
        rotuloAlertas.textProperty().bind(modelo.notificacoesAlertaProperty().asString());
        rotuloAvisos.textProperty().bind(modelo.notificacoesAvisoProperty().asString());
        faixaEmergencia.textProperty().bind(modelo.emergenciaProperty());
        faixaEmergencia.visibleProperty().bind(modelo.emergenciaProperty().isNotEmpty());
        faixaEmergencia.managedProperty().bind(faixaEmergencia.visibleProperty());
    }

    private void ligarTabela() {
        tabelaInstrumentos.setItems(modelo.instrumentos());
        tabelaInstrumentos.setPlaceholder(new Label("Nenhuma leitura registrada. Importe um arquivo de leituras."));
        colunaInstrumento.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().codigo()));
        colunaTipo.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().tipo()));
        colunaLeitura.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ultimaLeitura()));
        colunaMomento.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().momento()));
        colunaSituacao.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colunaSituacao.setCellFactory(coluna -> new TableCell<>() {
            @Override
            protected void updateItem(LinhaInstrumento linha, boolean vazia) {
                super.updateItem(linha, vazia);
                getStyleClass().removeIf(estilo -> estilo.startsWith("selo-"));
                if (vazia || linha == null) {
                    setText(null);
                    return;
                }
                setText(linha.situacaoTexto());
                getStyleClass().add("selo-" + linha.situacao().name().toLowerCase(Locale.ROOT));
            }
        });
        tabelaInstrumentos.setRowFactory(tabela -> new TableRow<>() {
            @Override
            protected void updateItem(LinhaInstrumento linha, boolean vazia) {
                super.updateItem(linha, vazia);
                getStyleClass().removeIf(estilo -> estilo.startsWith("linha-"));
                if (!vazia && linha != null) {
                    getStyleClass().add("linha-" + linha.situacao().name().toLowerCase(Locale.ROOT));
                }
            }
        });
        tabelaInstrumentos.getSelectionModel().selectedItemProperty()
                .addListener((obs, antes, agora) -> carregarSerie());
    }

    private void ligarGrafico() {
        rotuloTituloSerie.textProperty().bind(modelo.tituloSerieProperty());
        rotuloResumoSerie.textProperty().bind(modelo.resumoSerieProperty());
        seletorPeriodo.setItems(FXCollections.observableArrayList(PainelModelo.PERIODOS_DIAS));
        seletorPeriodo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer dias) {
                return dias == null ? "" : "Últimos " + dias + " dias";
            }

            @Override
            public Integer fromString(String texto) {
                return null;
            }
        });
        seletorPeriodo.valueProperty().bindBidirectional(modelo.periodoDiasProperty());
        seletorPeriodo.valueProperty().addListener((obs, antes, agora) -> carregarSerie());

        grafico.setAnimated(false);
        grafico.setLegendVisible(false);
        grafico.setCreateSymbols(true);
        eixoTempo.setAutoRanging(false);
        eixoTempo.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number momento) {
                return formatos.dataHoraCurta(Instant.ofEpochMilli(momento.longValue()));
            }

            @Override
            public Number fromString(String texto) {
                return null;
            }
        });
        eixoValor.setForceZeroInRange(false);
        eixoValor.labelProperty().bind(modelo.unidadeSerieProperty());
    }

    /** Busca de novo a situação da barragem e, depois, a série do instrumento escolhido. */
    private void recarregar() {
        var selecionado = codigoSelecionado();
        modelo.iniciarOperacao("Atualizando o painel…");
        segundoPlano.executar(
                () -> monitoramento.situacao(sessao.barragem()),
                situacao -> {
                    modelo.concluirOperacao();
                    modelo.aplicarSituacao(situacao);
                    selecionar(selecionado);
                },
                erro -> {
                    modelo.concluirOperacao();
                    avisar(erro);
                });
    }

    private void selecionar(String codigo) {
        var linhas = modelo.instrumentos();
        if (linhas.isEmpty()) {
            modelo.limparSerie();
            desenharGrafico();
            return;
        }
        var alvo = linhas.stream().filter(l -> l.codigo().equals(codigo)).findFirst().orElse(linhas.getFirst());
        if (alvo.equals(tabelaInstrumentos.getSelectionModel().getSelectedItem())) {
            carregarSerie();
        } else {
            tabelaInstrumentos.getSelectionModel().select(alvo);
        }
    }

    private String codigoSelecionado() {
        var linha = tabelaInstrumentos.getSelectionModel().getSelectedItem();
        return linha == null ? null : linha.codigo();
    }

    private void carregarSerie() {
        var codigo = codigoSelecionado();
        if (codigo == null) {
            modelo.limparSerie();
            desenharGrafico();
            return;
        }
        var periodo = modelo.periodo(relogio.instant());
        segundoPlano.executar(
                () -> monitoramento.serie(sessao.barragem(), new CodigoInstrumento(codigo), periodo),
                serie -> {
                    modelo.aplicarSerie(serie);
                    desenharGrafico();
                },
                this::avisar);
    }

    private void desenharGrafico() {
        var periodo = modelo.periodoSerieProperty().get();
        // sem instrumento escolhido, os eixos não têm o que mostrar
        grafico.setVisible(periodo != null);
        if (periodo == null) {
            grafico.getData().clear();
            legendaLimites.setText("");
            return;
        }
        ajustarEixoTempo(periodo);

        var leituras = new XYChart.Series<Number, Number>();
        leituras.setName("Leituras");
        for (var ponto : modelo.pontos()) {
            var dado = new XYChart.Data<Number, Number>(ponto.momento(), ponto.valor());
            var marca = new Region();
            marca.getStyleClass().addAll("ponto", ponto.emAlerta()
                    ? "ponto-" + ponto.severidade().name().toLowerCase(Locale.ROOT)
                    : "ponto-normal");
            Tooltip.install(marca, new Tooltip(formatos.dataHora(Instant.ofEpochMilli(ponto.momento())) + "\n"
                    + formatos.valor(ponto.valor(), modelo.unidadeSerieProperty().get())
                    + (ponto.emAlerta() ? "\n" + formatos.severidade(ponto.severidade()) : "")));
            dado.setNode(marca);
            leituras.getData().add(dado);
        }

        var series = new ArrayList<XYChart.Series<Number, Number>>();
        series.add(leituras);
        var limites = new ArrayList<String>();
        for (var limite : modelo.limites()) {
            var linha = new XYChart.Series<Number, Number>();
            linha.setName(limite.rotulo());
            linha.getData().add(semMarca(periodo.inicio().toEpochMilli(), limite.valor()));
            linha.getData().add(semMarca(periodo.fim().toEpochMilli(), limite.valor()));
            series.add(linha);
            limites.add("— " + limite.rotulo());
        }
        grafico.getData().setAll(series);
        leituras.getNode().getStyleClass().add("linha-leituras");
        for (int i = 0; i < modelo.limites().size(); i++) {
            var severidade = modelo.limites().get(i).severidade().name().toLowerCase(Locale.ROOT);
            series.get(i + 1).getNode().getStyleClass().addAll("linha-limite", "linha-limite-" + severidade);
        }
        legendaLimites.setText(String.join("    ", limites));
    }

    private static XYChart.Data<Number, Number> semMarca(long momento, double valor) {
        var dado = new XYChart.Data<Number, Number>(momento, valor);
        var marca = new Region();
        marca.setVisible(false);
        dado.setNode(marca);
        return dado;
    }

    private void ajustarEixoTempo(Periodo periodo) {
        double inicio = periodo.inicio().toEpochMilli();
        double fim = periodo.fim().toEpochMilli();
        eixoTempo.setLowerBound(inicio);
        eixoTempo.setUpperBound(fim);
        eixoTempo.setTickUnit((fim - inicio) / 6);
    }

    @FXML
    private void importar() {
        var escolha = new FileChooser();
        escolha.setTitle("Importar leituras");
        escolha.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Planilhas de leituras (CSV, XLSX, XLS)", List.of("*.csv", "*.xlsx", "*.xls")),
                new FileChooser.ExtensionFilter("Todos os arquivos", "*.*"));
        var arquivo = escolha.showOpenDialog(navegador.janela());
        if (arquivo == null) {
            return;
        }
        modelo.iniciarOperacao("Processando " + arquivo.getName() + " no motor de cálculo…");
        segundoPlano.executar(
                () -> importarMedicoes.executar(sessao.barragem(), arquivo.toPath()),
                resultado -> {
                    modelo.concluirOperacao();
                    var resumo = modelo.resumo(resultado);
                    Avisos.informar(navegador.janela(), "Importação de " + resumo.arquivo(), resumo.texto(), resumo.detalhes());
                    recarregar();
                },
                erro -> {
                    modelo.concluirOperacao();
                    avisar(erro);
                });
    }

    @FXML
    private void atualizar() {
        recarregar();
    }

    private void avisar(Throwable erro) {
        var mensagem = mensagens.de(erro, sessao.usuario());
        Avisos.mostrar(navegador.janela(), mensagem);
        if (mensagem.voltarParaEntrar()) {
            sessao.encerrar();
            navegador.irParaEntrar();
        }
    }

    private static void trocarEstilo(javafx.scene.Node no, String estilo, String prefixo) {
        no.getStyleClass().removeIf(e -> e.startsWith(prefixo));
        no.getStyleClass().add(estilo);
    }
}
