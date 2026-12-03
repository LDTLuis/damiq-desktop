package br.com.damiq.desktop.ui.painel;

import br.com.damiq.desktop.aplicacao.calculo.ConsultarCalculos;
import br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo;
import br.com.damiq.desktop.aplicacao.importacao.ImportarMedicoes;
import br.com.damiq.desktop.aplicacao.monitoramento.ConsultarMonitoramento;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.monitoramento.SituacaoBarragem;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarNotificacoes;
import br.com.damiq.desktop.aplicacao.notificacao.Notificacao;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.ui.comum.Avisos;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import br.com.damiq.desktop.ui.comum.SituacaoAtual;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

/**
 * Visão geral (UC-03, UC-09, RF-09): situação da barragem do usuário, instrumentos com a última leitura, série do
 * instrumento escolhido, últimos cálculos, notificações abertas ("Requer atenção", recolhível) e importação de
 * leituras. Atualiza a {@link SituacaoAtual}, que a janela principal mostra na barra de contexto e no trilho.
 */
public final class PainelControlador {

    /** Chave, nas propriedades de cada marca do gráfico, das classes CSS a aplicar depois de montado. */
    private static final String ESTILOS_MARCA = "damiq.estilos";

    /** O que a Visão geral consulta de uma vez, em segundo plano. */
    private record Dados(SituacaoBarragem situacao, List<Notificacao> notificacoes, List<ResumoCalculo> calculos) {}

    private final ConsultarMonitoramento monitoramento;
    private final ConsultarNotificacoes consultarNotificacoes;
    private final ConsultarCalculos consultarCalculos;
    private final ImportarMedicoes importarMedicoes;
    private final Sessao sessao;
    private final Navegador navegador;
    private final SegundoPlano segundoPlano;
    private final Mensagens mensagens;
    private final Formatos formatos;
    private final SituacaoAtual situacaoAtual;
    private final Clock relogio;
    private final PainelModelo modelo;

    @FXML private Label rotuloNivel;
    @FXML private Label rotuloEstado;
    @FXML private Label rotuloEstadoDados;
    @FXML private Label rotuloCriticas;
    @FXML private Label rotuloAlertas;
    @FXML private Label rotuloAvisos;
    @FXML private Label rotuloProcessamento;
    @FXML private Label rotuloOrigem;
    @FXML private Label faixaEmergencia;
    @FXML private Label rotuloResumoInstrumentos;
    @FXML private ProgressIndicator indicador;
    @FXML private Label rotuloStatus;
    @FXML private Button botaoImportar;
    @FXML private TableView<LinhaInstrumento> tabelaInstrumentos;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaMarca;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaInstrumento;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaTipo;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaLeitura;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaUnidade;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaMomento;
    @FXML private TableColumn<LinhaInstrumento, LinhaInstrumento> colunaEstado;
    @FXML private Label rotuloTituloSerie;
    @FXML private Label rotuloResumoSerie;
    @FXML private ToggleGroup grupoPeriodo;
    @FXML private ToggleButton periodo7;
    @FXML private ToggleButton periodo30;
    @FXML private ToggleButton periodo90;
    @FXML private LineChart<Number, Number> grafico;
    @FXML private NumberAxis eixoTempo;
    @FXML private NumberAxis eixoValor;
    @FXML private FlowPane legendaLimites;
    @FXML private VBox listaCalculos;
    @FXML private VBox painelAtencao;
    @FXML private VBox faixaAtencao;
    @FXML private Label contadorAtencao;
    @FXML private Label contadorFaixa;
    @FXML private VBox listaAtencao;

    public PainelControlador(
            ConsultarMonitoramento monitoramento,
            ConsultarNotificacoes consultarNotificacoes,
            ConsultarCalculos consultarCalculos,
            ImportarMedicoes importarMedicoes,
            Sessao sessao,
            Navegador navegador,
            SegundoPlano segundoPlano,
            Mensagens mensagens,
            Formatos formatos,
            SituacaoAtual situacaoAtual,
            Clock relogio) {
        this.monitoramento = Validacao.obrigatorio(monitoramento, "consultar monitoramento");
        this.consultarNotificacoes = Validacao.obrigatorio(consultarNotificacoes, "consultar notificações");
        this.consultarCalculos = Validacao.obrigatorio(consultarCalculos, "consultar cálculos");
        this.importarMedicoes = Validacao.obrigatorio(importarMedicoes, "importar medições");
        this.sessao = Validacao.obrigatorio(sessao, "sessão");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.segundoPlano = Validacao.obrigatorio(segundoPlano, "segundo plano");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
        this.situacaoAtual = Validacao.obrigatorio(situacaoAtual, "situação atual");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
        this.modelo = new PainelModelo(formatos);
    }

    @FXML
    private void initialize() {
        ligarSituacao();
        ligarTabela();
        ligarGrafico();
        ligarAtencao();
        modelo.podeImportarProperty().set(
                sessao.usuario().map(u -> u.permite(Permissao.REGISTRAR_LEITURAS)).orElse(false));
        botaoImportar.visibleProperty().bind(modelo.podeImportarProperty());
        botaoImportar.managedProperty().bind(botaoImportar.visibleProperty());
        botaoImportar.disableProperty().bind(modelo.ocupadoProperty());
        indicador.visibleProperty().bind(modelo.ocupadoProperty());
        indicador.managedProperty().bind(indicador.visibleProperty());
        rotuloStatus.textProperty().bind(modelo.statusOperacaoProperty());
        desenharGrafico();
        construirCalculos();
        construirAtencao();
        recarregar();
    }

    private void ligarSituacao() {
        rotuloNivel.textProperty().bind(modelo.nivelRespostaProperty());
        rotuloEstado.textProperty().bind(modelo.estadoBarragemProperty());
        trocarEstilo(rotuloEstado, modelo.estadoBarragemEstiloProperty().get());
        modelo.estadoBarragemEstiloProperty().addListener((obs, antes, agora) -> trocarEstilo(rotuloEstado, agora));
        rotuloEstadoDados.textProperty().bind(modelo.estadoDadosProperty());
        rotuloCriticas.textProperty().bind(modelo.notificacoesCriticasProperty().asString("■ %d"));
        rotuloAlertas.textProperty().bind(modelo.notificacoesAlertaProperty().asString("◆ %d"));
        rotuloAvisos.textProperty().bind(modelo.notificacoesAvisoProperty().asString("▲ %d"));
        rotuloProcessamento.textProperty().bind(modelo.ultimoProcessamentoProperty());
        rotuloOrigem.textProperty().bind(modelo.origemProcessamentoProperty());
        faixaEmergencia.textProperty().bind(modelo.emergenciaProperty());
        faixaEmergencia.visibleProperty().bind(modelo.emergenciaProperty().isNotEmpty());
        faixaEmergencia.managedProperty().bind(faixaEmergencia.visibleProperty());
        rotuloResumoInstrumentos.textProperty().bind(modelo.resumoInstrumentosProperty());
    }

    private void ligarTabela() {
        tabelaInstrumentos.setItems(modelo.instrumentos());
        tabelaInstrumentos.setPlaceholder(new Label("Nenhuma leitura registrada. Importe um arquivo de leituras."));
        // altura exata das linhas: a tabela não rola sozinha, a tela inteira rola
        tabelaInstrumentos.prefHeightProperty().bind(
                javafx.beans.binding.Bindings.size(modelo.instrumentos()).multiply(34).add(32).add(
                        javafx.beans.binding.Bindings.when(javafx.beans.binding.Bindings.isEmpty(modelo.instrumentos()))
                                .then(60).otherwise(0)));
        tabelaInstrumentos.minHeightProperty().bind(tabelaInstrumentos.prefHeightProperty());
        coluna(colunaMarca, linha -> estaSelecionada(linha) ? "▸" : "", linha -> "marca-selecao");
        coluna(colunaInstrumento, LinhaInstrumento::codigo, linha -> "mono");
        coluna(colunaTipo, LinhaInstrumento::tipo, linha -> "sec");
        coluna(colunaLeitura, LinhaInstrumento::valor, linha -> "numero");
        coluna(colunaUnidade, LinhaInstrumento::unidade, linha -> "sec");
        coluna(colunaMomento, LinhaInstrumento::momento, linha -> "mono");
        coluna(colunaEstado, LinhaInstrumento::estado, linha -> PainelModelo.estilo(linha.situacao()));
        tabelaInstrumentos.getSelectionModel().selectedItemProperty().addListener((obs, antes, agora) -> {
            tabelaInstrumentos.refresh();
            carregarSerie();
        });
    }

    private boolean estaSelecionada(LinhaInstrumento linha) {
        return linha.equals(tabelaInstrumentos.getSelectionModel().getSelectedItem());
    }

    private static void coluna(
            TableColumn<LinhaInstrumento, LinhaInstrumento> coluna,
            Function<LinhaInstrumento, String> texto,
            Function<LinhaInstrumento, String> estilo) {
        coluna.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        coluna.setCellFactory(c -> new TableCell<>() {
            private String estiloAtual;

            @Override
            protected void updateItem(LinhaInstrumento linha, boolean vazia) {
                super.updateItem(linha, vazia);
                if (estiloAtual != null) {
                    getStyleClass().remove(estiloAtual);
                    estiloAtual = null;
                }
                if (vazia || linha == null) {
                    setText(null);
                    return;
                }
                setText(texto.apply(linha));
                estiloAtual = estilo.apply(linha);
                getStyleClass().add(estiloAtual);
            }
        });
    }

    private void ligarGrafico() {
        rotuloTituloSerie.textProperty().bind(modelo.tituloSerieProperty());
        rotuloResumoSerie.textProperty().bind(modelo.resumoSerieProperty());
        periodo7.setUserData(7);
        periodo30.setUserData(30);
        periodo90.setUserData(90);
        grupoPeriodo.selectToggle(periodo30);
        grupoPeriodo.selectedToggleProperty().addListener((obs, antes, agora) -> {
            if (agora == null) {
                // o período é obrigatório: clicar de novo no escolhido não o desmarca
                grupoPeriodo.selectToggle(antes);
                return;
            }
            modelo.periodoDiasProperty().set((Integer) agora.getUserData());
            carregarSerie();
        });

        grafico.setAnimated(false);
        grafico.setLegendVisible(false);
        grafico.setCreateSymbols(true);
        eixoTempo.setAutoRanging(false);
        eixoTempo.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number momento) {
                return formatos.dia(Instant.ofEpochMilli(momento.longValue()));
            }

            @Override
            public Number fromString(String texto) {
                return null;
            }
        });
        eixoValor.setForceZeroInRange(false);
        eixoValor.labelProperty().bind(modelo.unidadeSerieProperty());
    }

    private void ligarAtencao() {
        painelAtencao.visibleProperty().bind(modelo.atencaoAbertaProperty());
        painelAtencao.managedProperty().bind(painelAtencao.visibleProperty());
        faixaAtencao.visibleProperty().bind(modelo.atencaoAbertaProperty().not());
        faixaAtencao.managedProperty().bind(faixaAtencao.visibleProperty());
        contadorFaixa.textProperty().bind(contadorAtencao.textProperty());
    }

    /** Busca de novo a situação, as notificações abertas e os cálculos; depois a série do instrumento escolhido. */
    private void recarregar() {
        var selecionado = codigoSelecionado();
        modelo.iniciarOperacao("Atualizando…");
        segundoPlano.executar(
                () -> {
                    var barragem = sessao.barragem();
                    return new Dados(monitoramento.situacao(barragem), consultarNotificacoes.abertas(barragem),
                            consultarCalculos.listar(barragem));
                },
                dados -> {
                    modelo.concluirOperacao();
                    modelo.aplicarSituacao(dados.situacao());
                    modelo.aplicarNotificacoes(dados.notificacoes());
                    modelo.aplicarCalculos(dados.calculos());
                    situacaoAtual.atualizar(modelo.nivelPaeProperty().get(), modelo.totalNotificacoes(), formatos);
                    construirAtencao();
                    construirCalculos();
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
        var alvo = linhas.stream().filter(l -> l.codigo().equals(codigo)).findFirst()
                .or(() -> linhas.stream().filter(l -> l.situacao() != Severidade.OK)
                        .max((a, b) -> a.situacao().compareTo(b.situacao())))
                .orElse(linhas.getFirst());
        if (alvo.equals(tabelaInstrumentos.getSelectionModel().getSelectedItem())) {
            // mesma linha (a lista foi recarregada): a seleção não muda, então a série é buscada aqui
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
        grafico.setManaged(periodo != null);
        legendaLimites.getChildren().clear();
        if (periodo == null) {
            grafico.getData().clear();
            return;
        }
        ajustarEixoTempo(periodo);

        var leituras = new XYChart.Series<Number, Number>();
        for (var ponto : modelo.pontos()) {
            var dado = new XYChart.Data<Number, Number>(ponto.momento(), ponto.valor());
            dado.setNode(marca(ponto));
            leituras.getData().add(dado);
        }
        var series = new ArrayList<XYChart.Series<Number, Number>>();
        series.add(leituras);
        for (var limite : modelo.limites()) {
            var linha = new XYChart.Series<Number, Number>();
            linha.getData().add(semMarca(periodo.inicio().toEpochMilli(), limite.valor()));
            linha.getData().add(semMarca(periodo.fim().toEpochMilli(), limite.valor()));
            series.add(linha);
            var legenda = new Label("– – " + limite.rotulo());
            legenda.getStyleClass().add("legenda-" + limite.severidade().name().toLowerCase(Locale.ROOT));
            legendaLimites.getChildren().add(legenda);
        }
        grafico.getData().setAll(series);
        // o gráfico redefine as classes de cada marca ao incluí-la: as nossas entram depois
        for (var dado : leituras.getData()) {
            @SuppressWarnings("unchecked")
            var estilos = (List<String>) dado.getNode().getProperties().get(ESTILOS_MARCA);
            if (estilos != null) {
                dado.getNode().getStyleClass().addAll(estilos);
            }
        }
        leituras.getNode().getStyleClass().add("linha-leituras");
        for (int i = 0; i < modelo.limites().size(); i++) {
            var severidade = modelo.limites().get(i).severidade().name().toLowerCase(Locale.ROOT);
            series.get(i + 1).getNode().getStyleClass().addAll("linha-limite", "linha-limite-" + severidade);
        }
    }

    /** Leitura normal: marca invisível (aparece ao passar o mouse); em alerta: o símbolo do estado. */
    private Node marca(PontoGrafico ponto) {
        var dica = new Tooltip(formatos.dataHora(Instant.ofEpochMilli(ponto.momento())) + "\n"
                + formatos.valor(ponto.valor(), modelo.unidadeSerieProperty().get())
                + (ponto.emAlerta() ? "\n" + formatos.estado(ponto.severidade()) : ""));
        dica.setShowDelay(javafx.util.Duration.millis(150));
        if (!ponto.emAlerta()) {
            var marca = new Region();
            marca.getProperties().put(ESTILOS_MARCA, List.of("ponto-leitura"));
            Tooltip.install(marca, dica);
            return marca;
        }
        var marca = new Label(Formatos.simbolo(ponto.severidade()));
        marca.getProperties().put(ESTILOS_MARCA,
                List.of("marcador", "marcador-" + ponto.severidade().name().toLowerCase(Locale.ROOT)));
        Tooltip.install(marca, dica);
        return marca;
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

    private void construirAtencao() {
        contadorAtencao.setText(String.valueOf(modelo.notificacoes().size()));
        listaAtencao.getChildren().clear();
        if (modelo.notificacoes().isEmpty()) {
            var vazio = new Label("Nenhuma notificação aberta.");
            vazio.getStyleClass().add("estado-vazio");
            listaAtencao.getChildren().add(vazio);
            return;
        }
        for (var notificacao : modelo.notificacoes()) {
            var estado = new Label(notificacao.estado());
            estado.getStyleClass().addAll(PainelModelo.estilo(notificacao.severidade()));
            estado.setStyle("-fx-font-weight: bold");
            var instrumento = new Label(notificacao.instrumento());
            instrumento.getStyleClass().add("mono");
            instrumento.setStyle("-fx-font-weight: bold");
            var espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            var hora = new Label(notificacao.hora());
            hora.getStyleClass().addAll("mono", "fraco");
            var cabecalho = new HBox(8, estado, instrumento, espaco, hora);
            var mensagem = new Label(notificacao.mensagem());
            mensagem.setWrapText(true);
            var linha = new VBox(cabecalho, mensagem);
            linha.getStyleClass().add("linha-lista");
            listaAtencao.getChildren().add(linha);
        }
    }

    private void construirCalculos() {
        listaCalculos.getChildren().clear();
        if (modelo.calculos().isEmpty()) {
            var vazio = new Label("Nenhum cálculo registrado ainda.");
            vazio.getStyleClass().add("estado-vazio");
            listaCalculos.getChildren().add(vazio);
            return;
        }
        for (var calculo : modelo.calculos()) {
            var momento = new Label(calculo.momento());
            momento.getStyleClass().addAll("mono", "secundario");
            momento.setMinWidth(130);
            var titulo = new Label(calculo.titulo());
            var espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            var estado = new Label(calculo.estado());
            estado.getStyleClass().add(PainelModelo.estilo(calculo.status()));
            var quem = new Label(calculo.quem());
            quem.getStyleClass().add("secundario");
            var linha = new HBox(14, momento, titulo, espaco, estado, quem);
            linha.getStyleClass().add("linha-lista");
            listaCalculos.getChildren().add(linha);
        }
    }

    @FXML
    private void alternarAtencao() {
        modelo.alternarAtencao();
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

    private static void trocarEstilo(Node no, String estilo) {
        no.getStyleClass().removeIf(e -> e.startsWith("estado-"));
        no.getStyleClass().add(estilo);
    }
}
