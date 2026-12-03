package br.com.damiq.desktop.ui.acesso;

import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Estado da tela Entrar. A senha não fica aqui: só o fato de estar preenchida (ela vai direto em {@code char[]}). */
public final class EntrarModelo {

    /** Para onde ir depois de entrar. */
    public enum Destino {
        TROCAR_SENHA,
        PRINCIPAL
    }

    private final StringProperty login = new SimpleStringProperty("");
    private final BooleanProperty senhaPreenchida = new SimpleBooleanProperty(false);
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final BooleanBinding podeEntrar = Bindings.createBooleanBinding(
            () -> !login.get().isBlank() && senhaPreenchida.get() && !ocupado.get(), login, senhaPreenchida, ocupado);

    public StringProperty loginProperty() {
        return login;
    }

    public BooleanProperty senhaPreenchidaProperty() {
        return senhaPreenchida;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    public BooleanBinding podeEntrar() {
        return podeEntrar;
    }

    /** Login sem espaços nas pontas, como o usuário costuma digitar. */
    public String login() {
        return login.get().strip();
    }

    public void iniciarTentativa() {
        mensagem.set("");
        ocupado.set(true);
    }

    /** MSG-01, MSG-02 e MSG-03 do catálogo, pelo motivo da recusa (nunca diz se o login existe). */
    public void recusada(EntradaRecusadaException recusa) {
        ocupado.set(false);
        mensagem.set(switch (recusa.motivo()) {
            case CREDENCIAIS_INVALIDAS -> "Login ou senha incorretos";
            case BLOQUEADO -> "Usuário bloqueado; procure o administrador";
            case BARRAGEM_INDISPONIVEL -> "A barragem deste usuário não está mais cadastrada; procure o administrador";
        });
    }

    /** Outra falha (banco, disco): mensagem já convertida pelo {@code Mensagens}. */
    public void falhou(String texto) {
        ocupado.set(false);
        mensagem.set(texto);
    }

    /** Com troca de senha pendente, só a tela de troca abre (regra 4 do Guia do front). */
    public Destino entrou(Usuario usuario) {
        ocupado.set(false);
        mensagem.set("");
        return usuario.trocarSenha() ? Destino.TROCAR_SENHA : Destino.PRINCIPAL;
    }
}
