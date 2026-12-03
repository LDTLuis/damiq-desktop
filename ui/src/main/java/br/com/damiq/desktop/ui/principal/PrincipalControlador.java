package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.ui.comum.Avisos;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Janela principal: cabeçalho com usuário e barragem (da {@link Sessao}), menu por permissão e o conteúdo. */
public final class PrincipalControlador {

    private final Sessao sessao;
    private final ConsultarBarragens consultarBarragens;
    private final Navegador navegador;
    private final Mensagens mensagens;
    private final PrincipalModelo modelo;

    @FXML
    private Label rotuloBarragem;

    @FXML
    private Label marcaTeste;

    @FXML
    private Label rotuloUsuario;

    @FXML
    private VBox menu;

    @FXML
    private StackPane conteudo;

    public PrincipalControlador(
            Sessao sessao,
            ConsultarBarragens consultarBarragens,
            Navegador navegador,
            Mensagens mensagens,
            Formatos formatos) {
        this.sessao = Validacao.obrigatorio(sessao, "sessão");
        this.consultarBarragens = Validacao.obrigatorio(consultarBarragens, "consultar barragens");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
        this.modelo = new PrincipalModelo(formatos);
    }

    @FXML
    private void initialize() {
        rotuloBarragem.textProperty().bind(modelo.barragemProperty());
        rotuloUsuario.textProperty().bind(modelo.usuarioProperty());
        marcaTeste.visibleProperty().bind(modelo.barragemTesteProperty());
        marcaTeste.managedProperty().bind(marcaTeste.visibleProperty());
        try {
            // consulta local e rápida (uma linha do banco): pode ficar na thread da tela
            modelo.carregar(sessao.exigirUsuario(), consultarBarragens.doUsuario());
        } catch (RuntimeException e) {
            var mensagem = mensagens.de(e, sessao.usuario());
            Platform.runLater(() -> {
                Avisos.mostrar(navegador.janela(), mensagem);
                sair();
            });
            return;
        }
        montarMenu();
        if (modelo.selecionadoProperty().get() == ItemMenu.PAINEL) {
            conteudo.getChildren().setAll(navegador.carregar("painel/painel.fxml"));
        }
    }

    private void montarMenu() {
        menu.getChildren().clear();
        for (var item : modelo.itens()) {
            var botao = new Button(item.rotulo());
            botao.getStyleClass().add("item-menu");
            botao.setMaxWidth(Double.MAX_VALUE);
            // telas das próximas entregas: visíveis (o usuário vê o que poderá fazer), mas desativadas
            botao.setDisable(!item.disponivel());
            if (item == modelo.selecionadoProperty().get()) {
                botao.getStyleClass().add("item-menu-selecionado");
            }
            menu.getChildren().add(botao);
        }
    }

    @FXML
    private void sair() {
        sessao.encerrar();
        navegador.irParaEntrar();
    }
}
