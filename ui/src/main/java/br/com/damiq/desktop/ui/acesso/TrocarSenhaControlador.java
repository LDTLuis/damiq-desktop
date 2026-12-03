package br.com.damiq.desktop.ui.acesso;

import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.aplicacao.usuario.TrocarSenha;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.ui.comum.Avisos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import java.util.Arrays;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;

/** Troca de senha obrigatória (UC-01), aberta logo depois de entrar quando o cadastro pede. */
public final class TrocarSenhaControlador {

    private final TrocarSenha trocarSenha;
    private final Sessao sessao;
    private final Navegador navegador;
    private final SegundoPlano segundoPlano;
    private final Mensagens mensagens;
    private final TrocarSenhaModelo modelo = new TrocarSenhaModelo();

    @FXML
    private Label rotuloSaudacao;

    @FXML
    private PasswordField campoAtual;

    @FXML
    private PasswordField campoNova;

    @FXML
    private PasswordField campoConfirmacao;

    @FXML
    private Label rotuloMensagem;

    @FXML
    private Button botaoTrocar;

    @FXML
    private ProgressIndicator indicador;

    @FXML
    private Button botaoSair;

    public TrocarSenhaControlador(
            TrocarSenha trocarSenha, Sessao sessao, Navegador navegador, SegundoPlano segundoPlano, Mensagens mensagens) {
        this.trocarSenha = Validacao.obrigatorio(trocarSenha, "trocar senha");
        this.sessao = Validacao.obrigatorio(sessao, "sessão");
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
        this.segundoPlano = Validacao.obrigatorio(segundoPlano, "segundo plano");
        this.mensagens = Validacao.obrigatorio(mensagens, "mensagens");
    }

    @FXML
    private void initialize() {
        sessao.usuario().ifPresent(usuario -> modelo.usuario(usuario.nome()));
        rotuloSaudacao.textProperty().bind(modelo.saudacaoProperty());
        rotuloMensagem.textProperty().bind(modelo.mensagemProperty());
        rotuloMensagem.visibleProperty().bind(modelo.mensagemProperty().isNotEmpty());
        rotuloMensagem.managedProperty().bind(rotuloMensagem.visibleProperty());
        modelo.camposPreenchidosProperty().bind(campoAtual.textProperty().isNotEmpty()
                .and(campoNova.textProperty().isNotEmpty())
                .and(campoConfirmacao.textProperty().isNotEmpty()));
        botaoTrocar.disableProperty().bind(modelo.podeTrocar().not());
        indicador.visibleProperty().bind(modelo.ocupadoProperty());
        if (!obrigatoria()) {
            // pedida pelo menu do usuário: desistir volta à janela principal, sem sair do sistema
            botaoSair.setText("Cancelar");
            sessao.usuario().ifPresent(usuario -> modelo.voluntaria(usuario.nome()));
        }
        Platform.runLater(campoAtual::requestFocus);
    }

    /** Troca exigida pelo cadastro: até trocar, só resta sair. */
    private boolean obrigatoria() {
        return sessao.usuario().map(u -> u.trocarSenha()).orElse(true);
    }

    @FXML
    private void trocar() {
        if (!modelo.podeTrocar().get()) {
            return;
        }
        var atual = copiar(campoAtual);
        var nova = copiar(campoNova);
        var confirmacao = copiar(campoConfirmacao);
        var problema = modelo.conferir(atual, nova, confirmacao);
        Arrays.fill(confirmacao, '\0');
        if (problema.isPresent()) {
            Arrays.fill(atual, '\0');
            Arrays.fill(nova, '\0');
            modelo.recusada(problema.get());
            return;
        }
        modelo.iniciarTroca();
        segundoPlano.executar(
                () -> {
                    try {
                        return trocarSenha.executar(atual, nova);
                    } finally {
                        Arrays.fill(atual, '\0');
                        Arrays.fill(nova, '\0');
                    }
                },
                usuario -> {
                    modelo.concluida();
                    Avisos.informar(navegador.janela(), "Senha", TrocarSenhaModelo.SUCESSO, null);
                    navegador.irParaPrincipal();
                },
                erro -> {
                    var mensagem = mensagens.de(erro, sessao.usuario());
                    if (mensagem.voltarParaEntrar()) {
                        sair();
                        return;
                    }
                    modelo.recusada(mensagem.texto());
                });
    }

    /**
     * Desiste da troca: se ela é obrigatória, a sessão é encerrada e a tela volta para Entrar; se foi pedida pelo
     * menu do usuário, volta à janela principal.
     */
    @FXML
    private void sair() {
        if (!obrigatoria() && sessao.usuario().isPresent()) {
            navegador.irParaPrincipal();
            return;
        }
        sessao.encerrar();
        navegador.irParaEntrar();
    }

    private static char[] copiar(PasswordField campo) {
        var texto = campo.getCharacters();
        var senha = new char[texto.length()];
        for (int i = 0; i < senha.length; i++) {
            senha[i] = texto.charAt(i);
        }
        campo.clear();
        return senha;
    }
}
