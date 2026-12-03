package br.com.damiq.desktop.ui.acesso;

import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException;
import br.com.damiq.desktop.aplicacao.usuario.Entrar;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import java.util.Arrays;
import java.util.Optional;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;

/** Tela Entrar (UC-01): login e senha conferidos no aparelho. */
public final class EntrarControlador {

    private final Entrar entrar;
    private final Navegador navegador;
    private final SegundoPlano segundoPlano;
    private final Mensagens mensagens;
    private final EntrarModelo modelo = new EntrarModelo();

    @FXML
    private TextField campoLogin;

    @FXML
    private PasswordField campoSenha;

    @FXML
    private Label rotuloMensagem;

    @FXML
    private Button botaoEntrar;

    @FXML
    private ProgressIndicator indicador;

    public EntrarControlador(Entrar entrar, Navegador navegador, SegundoPlano segundoPlano, Mensagens mensagens) {
        this.entrar = Validacao.obrigatorio(entrar, "entrar");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.segundoPlano = Validacao.obrigatorio(segundoPlano, "segundo plano");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
    }

    @FXML
    private void initialize() {
        campoLogin.textProperty().bindBidirectional(modelo.loginProperty());
        modelo.senhaPreenchidaProperty().bind(campoSenha.textProperty().isNotEmpty());
        rotuloMensagem.textProperty().bind(modelo.mensagemProperty());
        rotuloMensagem.visibleProperty().bind(modelo.mensagemProperty().isNotEmpty());
        rotuloMensagem.managedProperty().bind(rotuloMensagem.visibleProperty());
        botaoEntrar.disableProperty().bind(modelo.podeEntrar().not());
        indicador.visibleProperty().bind(modelo.ocupadoProperty());
        campoLogin.disableProperty().bind(modelo.ocupadoProperty());
        campoSenha.disableProperty().bind(modelo.ocupadoProperty());
        Platform.runLater(campoLogin::requestFocus);
    }

    @FXML
    private void entrar() {
        if (!modelo.podeEntrar().get()) {
            return;
        }
        var login = modelo.login();
        var senha = copiarSenha();
        modelo.iniciarTentativa();
        // bcrypt e banco: fora da thread da tela
        segundoPlano.executar(
                () -> {
                    try {
                        return entrar.executar(login, senha);
                    } finally {
                        Arrays.fill(senha, '\0');
                    }
                },
                usuario -> {
                    switch (modelo.entrou(usuario)) {
                        case TROCAR_SENHA -> navegador.irParaTrocarSenha();
                        case PRINCIPAL -> navegador.irParaPrincipal();
                    }
                },
                erro -> {
                    if (erro instanceof EntradaRecusadaException recusa) {
                        modelo.recusada(recusa);
                    } else {
                        modelo.falhou(mensagens.de(erro, Optional.empty()).texto());
                    }
                    campoSenha.requestFocus();
                });
    }

    /** Copia a senha do campo para um {@code char[]} e limpa o campo (a senha não fica em {@code String}). */
    private char[] copiarSenha() {
        var texto = campoSenha.getCharacters();
        var senha = new char[texto.length()];
        for (int i = 0; i < senha.length; i++) {
            senha[i] = texto.charAt(i);
        }
        campoSenha.clear();
        return senha;
    }
}
