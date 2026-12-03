package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.util.Arrays;
import java.util.Optional;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Estado da janela principal: quem está conectado, a barragem dele, os módulos do trilho conforme as permissões e a
 * barra de status.
 */
public final class PrincipalModelo {

    private final Formatos formatos;
    private final StringProperty usuario = new SimpleStringProperty("");
    private final StringProperty perfil = new SimpleStringProperty("");
    private final StringProperty identificacao = new SimpleStringProperty("");
    private final StringProperty barragem = new SimpleStringProperty("");
    private final BooleanProperty barragemTeste = new SimpleBooleanProperty(false);
    private final ObservableList<ItemMenu> itens = FXCollections.observableArrayList();
    private final ObjectProperty<ItemMenu> selecionado = new SimpleObjectProperty<>();
    private final StringProperty motor = new SimpleStringProperty("");
    private final BooleanProperty motorDisponivel = new SimpleBooleanProperty(false);
    private final BooleanProperty barraStatusVisivel = new SimpleBooleanProperty(true);

    public PrincipalModelo(Formatos formatos) {
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
    }

    /**
     * @param versaoMotor versão do motor de cálculo, vazia se ele não respondeu ao iniciar
     */
    public void carregar(Usuario conectado, Barragem barragemDoUsuario, Optional<String> versaoMotor) {
        usuario.set(conectado.nome());
        perfil.set(formatos.perfil(conectado.perfil()));
        identificacao.set(conectado.login().valor() + " · " + barragemDoUsuario.nome());
        barragem.set(barragemDoUsuario.nome());
        barragemTeste.set(barragemDoUsuario.teste());
        itens.setAll(Arrays.stream(ItemMenu.values())
                .filter(item -> !item.rodape() && item.visivelPara(conectado))
                .toList());
        selecionado.set(itens.contains(ItemMenu.VISAO_GERAL) ? ItemMenu.VISAO_GERAL : null);
        motorDisponivel.set(versaoMotor.isPresent());
        motor.set(versaoMotor.map(v -> "● motor de cálculo " + v).orElse("✕ motor de cálculo indisponível"));
    }

    /** Abre um item que já tem tela; os demais são ignorados. */
    public boolean abrir(ItemMenu item) {
        if (!item.disponivel()) {
            return false;
        }
        selecionado.set(item);
        return true;
    }

    public StringProperty usuarioProperty() {
        return usuario;
    }

    public StringProperty perfilProperty() {
        return perfil;
    }

    /** Ex.: "eng.demo · Barragem de Demonstração", no alto do menu do usuário. */
    public StringProperty identificacaoProperty() {
        return identificacao;
    }

    public StringProperty barragemProperty() {
        return barragem;
    }

    /** Barragem de teste (UAT): a barra de contexto mostra "TESTE" e a de status avisa que os dados podem ser apagados. */
    public BooleanProperty barragemTesteProperty() {
        return barragemTeste;
    }

    /** Módulos do trilho (sem Configurações, que fica no pé e aparece para todos). */
    public ObservableList<ItemMenu> itens() {
        return itens;
    }

    public ObjectProperty<ItemMenu> selecionadoProperty() {
        return selecionado;
    }

    /** Ex.: "● motor de cálculo 1.0.1". */
    public StringProperty motorProperty() {
        return motor;
    }

    public BooleanProperty motorDisponivelProperty() {
        return motorDisponivel;
    }

    /** Barra de status (rodapé) visível; escondida, sobra só a alça com a seta para mostrá-la de novo. */
    public BooleanProperty barraStatusVisivelProperty() {
        return barraStatusVisivel;
    }

    /** Esconde ou mostra a barra de status. */
    public void alternarBarraStatus() {
        barraStatusVisivel.set(!barraStatusVisivel.get());
    }

    public String fuso() {
        return formatos.descricaoFuso();
    }
}
