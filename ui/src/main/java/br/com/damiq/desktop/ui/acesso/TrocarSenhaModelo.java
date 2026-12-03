package br.com.damiq.desktop.ui.acesso;

import java.util.Arrays;
import java.util.Optional;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Estado da tela Trocar senha. As senhas ficam nos campos e vão em {@code char[]}; aqui só a conferência que não
 * depende do back (campos preenchidos, confirmação igual). A política de senha é do back ({@code TrocarSenha}).
 */
public final class TrocarSenhaModelo {

    /** MSG-11. */
    public static final String SUCESSO = "Senha alterada com sucesso";

    private final StringProperty saudacao = new SimpleStringProperty("");
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final BooleanProperty camposPreenchidos = new SimpleBooleanProperty(false);
    private final BooleanBinding podeTrocar =
            Bindings.createBooleanBinding(() -> camposPreenchidos.get() && !ocupado.get(), camposPreenchidos, ocupado);

    public StringProperty saudacaoProperty() {
        return saudacao;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    public BooleanProperty camposPreenchidosProperty() {
        return camposPreenchidos;
    }

    public BooleanBinding podeTrocar() {
        return podeTrocar;
    }

    /** Troca obrigatória (cadastro pede): MSG-04. */
    public void usuario(String nome) {
        saudacao.set(nome + ", troque a senha antes de continuar");
    }

    /** Troca pedida pelo próprio usuário, pelo menu. */
    public void voluntaria(String nome) {
        saudacao.set(nome + ", escolha uma senha nova");
    }

    /** @return o problema a mostrar, ou vazio se a troca pode seguir para o back */
    public Optional<String> conferir(char[] atual, char[] nova, char[] confirmacao) {
        if (vazia(atual) || vazia(nova) || vazia(confirmacao)) {
            return Optional.of("Preencha a senha atual, a nova e a confirmação");
        }
        if (!Arrays.equals(nova, confirmacao)) {
            return Optional.of("A confirmação não confere com a senha nova");
        }
        return Optional.empty();
    }

    public void iniciarTroca() {
        mensagem.set("");
        ocupado.set(true);
    }

    public void recusada(String texto) {
        ocupado.set(false);
        mensagem.set(texto);
    }

    public void concluida() {
        ocupado.set(false);
        mensagem.set("");
    }

    private static boolean vazia(char[] senha) {
        return senha == null || senha.length == 0;
    }
}
