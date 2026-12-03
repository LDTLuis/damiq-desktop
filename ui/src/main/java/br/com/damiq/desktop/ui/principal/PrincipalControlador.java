package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.ui.comum.Avisos;
import br.com.damiq.desktop.ui.comum.EstadoAplicativo;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.PreferenciasInterface;
import br.com.damiq.desktop.ui.comum.SituacaoAtual;
import java.util.EnumMap;
import java.util.Map;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * Janela principal: barra de contexto (barragem, nível do PAE, usuário), trilho de módulos conforme as permissões,
 * área de conteúdo e barra de status. A barragem vem da {@link Sessao}; o nível do PAE e o contador de notificações
 * vêm da {@link SituacaoAtual}, atualizada pela Visão geral.
 */
public final class PrincipalControlador {

    private final Sessao sessao;
    private final ConsultarBarragens consultarBarragens;
    private final Navegador navegador;
    private final Mensagens mensagens;
    private final SituacaoAtual situacaoAtual;
    private final EstadoAplicativo estadoAplicativo;
    private final PreferenciasInterface preferencias;
    private final PrincipalModelo modelo;
    private final Map<ItemMenu, Button> botoes = new EnumMap<>(ItemMenu.class);

    @FXML
    private Label rotuloBarragem;

    @FXML
    private Label marcaTeste;

    @FXML
    private Region quadradoPae;

    @FXML
    private Label rotuloPae;

    @FXML
    private MenuButton menuUsuario;

    @FXML
    private MenuItem itemIdentificacao;

    @FXML
    private VBox trilho;

    @FXML
    private StackPane conteudo;

    @FXML
    private Label statusMotor;

    @FXML
    private Label statusTeste;

    @FXML
    private Label statusFuso;

    @FXML
    private HBox barraStatus;

    @FXML
    private HBox alcaStatus;

    public PrincipalControlador(
            Sessao sessao,
            ConsultarBarragens consultarBarragens,
            Navegador navegador,
            Mensagens mensagens,
            Formatos formatos,
            SituacaoAtual situacaoAtual,
            EstadoAplicativo estadoAplicativo,
            PreferenciasInterface preferencias) {
        this.sessao = Validacao.obrigatorio(sessao, "sessão");
        this.consultarBarragens = Validacao.obrigatorio(consultarBarragens, "consultar barragens");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
        this.situacaoAtual = Validacao.obrigatorio(situacaoAtual, "situação atual");
        this.estadoAplicativo = Validacao.obrigatorio(estadoAplicativo, "estado do aplicativo");
        this.preferencias = Validacao.obrigatorio(preferencias, "preferências");
        this.modelo = new PrincipalModelo(formatos);
    }

    @FXML
    private void initialize() {
        rotuloBarragem.textProperty().bind(modelo.barragemProperty());
        marcaTeste.visibleProperty().bind(modelo.barragemTesteProperty());
        marcaTeste.managedProperty().bind(marcaTeste.visibleProperty());
        rotuloPae.textProperty().bind(situacaoAtual.nivelPaeProperty());
        trocarEstiloPae(situacaoAtual.nivelPaeEstiloProperty().get());
        situacaoAtual.nivelPaeEstiloProperty().addListener((obs, antes, agora) -> trocarEstiloPae(agora));
        menuUsuario.textProperty().bind(modelo.usuarioProperty().concat(" · ").concat(modelo.perfilProperty()));
        itemIdentificacao.textProperty().bind(modelo.identificacaoProperty());
        statusMotor.textProperty().bind(modelo.motorProperty());
        statusTeste.visibleProperty().bind(modelo.barragemTesteProperty());
        statusTeste.managedProperty().bind(statusTeste.visibleProperty());
        modelo.barraStatusVisivelProperty().set(preferencias.barraStatusVisivel());
        barraStatus.visibleProperty().bind(modelo.barraStatusVisivelProperty());
        barraStatus.managedProperty().bind(barraStatus.visibleProperty());
        alcaStatus.visibleProperty().bind(modelo.barraStatusVisivelProperty().not());
        alcaStatus.managedProperty().bind(alcaStatus.visibleProperty());
        modelo.barraStatusVisivelProperty().addListener((obs, antes, agora) -> preferencias.guardarBarraStatus(agora));
        try {
            // consulta local e rápida (uma linha do banco): pode ficar na thread da tela
            modelo.carregar(sessao.exigirUsuario(), consultarBarragens.doUsuario(), estadoAplicativo.versaoMotor());
        } catch (RuntimeException e) {
            var mensagem = mensagens.de(e, sessao.usuario());
            Platform.runLater(() -> {
                Avisos.mostrar(navegador.janela(), mensagem);
                sair();
            });
            return;
        }
        statusMotor.getStyleClass().add(modelo.motorDisponivelProperty().get() ? "status-ok" : "status-erro");
        statusFuso.setText(modelo.fuso());
        montarTrilho();
        modelo.selecionadoProperty().addListener((obs, antes, agora) -> mostrar(agora));
        mostrar(modelo.selecionadoProperty().get());
    }

    private void montarTrilho() {
        trilho.getChildren().clear();
        botoes.clear();
        for (var item : modelo.itens()) {
            trilho.getChildren().add(botao(item));
        }
        var espaco = new Region();
        VBox.setVgrow(espaco, javafx.scene.layout.Priority.ALWAYS);
        trilho.getChildren().add(espaco);
        var configuracoes = botao(ItemMenu.CONFIGURACOES);
        configuracoes.getStyleClass().add("item-trilho-rodape");
        trilho.getChildren().add(configuracoes);
    }

    private Button botao(ItemMenu item) {
        var icone = new SVGPath();
        icone.setContent(item.icone());
        icone.getStyleClass().add("icone");
        var grafico = new StackPane(icone);
        grafico.setMinSize(24, 24);
        if (item == ItemMenu.NOTIFICACOES) {
            var contador = new Label();
            contador.getStyleClass().add("contador-trilho");
            contador.textProperty().bind(situacaoAtual.notificacoesAbertasProperty().asString());
            contador.visibleProperty().bind(situacaoAtual.notificacoesAbertasProperty().greaterThan(0));
            StackPane.setAlignment(contador, Pos.TOP_RIGHT);
            contador.setTranslateX(12);
            contador.setTranslateY(-4);
            grafico.getChildren().add(contador);
        }
        var botao = new Button(item.rotulo(), grafico);
        botao.getStyleClass().add("item-trilho");
        botao.setMaxWidth(Double.MAX_VALUE);
        // telas das próximas entregas: visíveis (o usuário vê o que poderá fazer), mas desativadas
        botao.setDisable(!item.disponivel());
        botao.setOnAction(evento -> modelo.abrir(item));
        botoes.put(item, botao);
        return botao;
    }

    private void mostrar(ItemMenu item) {
        botoes.forEach((chave, botao) -> {
            botao.getStyleClass().remove("item-trilho-ativo");
            if (chave == item) {
                botao.getStyleClass().add("item-trilho-ativo");
            }
        });
        if (item == null || item.visao() == null) {
            conteudo.getChildren().clear();
            return;
        }
        conteudo.getChildren().setAll(navegador.carregar(item.visao()));
    }

    private void trocarEstiloPae(String estilo) {
        quadradoPae.getStyleClass().removeIf(c -> c.startsWith("pae-") && !c.equals("pae-quadrado"));
        quadradoPae.getStyleClass().add(estilo);
    }

    /** Seta no fim da barra de status (esconde) ou na alça que sobra (mostra de novo). */
    @FXML
    private void alternarBarraStatus() {
        modelo.alternarBarraStatus();
    }

    @FXML
    private void trocarSenha() {
        navegador.irParaTrocarSenha();
    }

    @FXML
    private void sair() {
        sessao.encerrar();
        navegador.irParaEntrar();
    }
}
