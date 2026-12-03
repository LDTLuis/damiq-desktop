package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.util.Arrays;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** Estado da janela principal: quem está conectado, a barragem dele e o menu conforme as permissões. */
public final class PrincipalModelo {

    private final Formatos formatos;
    private final StringProperty usuario = new SimpleStringProperty("");
    private final StringProperty barragem = new SimpleStringProperty("");
    private final BooleanProperty barragemTeste = new SimpleBooleanProperty(false);
    private final ObservableList<ItemMenu> itens = FXCollections.observableArrayList();
    private final ObjectProperty<ItemMenu> selecionado = new SimpleObjectProperty<>();

    public PrincipalModelo(Formatos formatos) {
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
    }

    /** Ex.: usuário "Engenheira Responsável · Engenheiro"; barragem "Barragem de Demonstração". */
    public void carregar(Usuario conectado, Barragem barragemDoUsuario) {
        usuario.set(conectado.nome() + " · " + formatos.perfil(conectado.perfil()));
        barragem.set(barragemDoUsuario.nome());
        barragemTeste.set(barragemDoUsuario.teste());
        itens.setAll(Arrays.stream(ItemMenu.values()).filter(item -> item.visivelPara(conectado)).toList());
        selecionado.set(itens.contains(ItemMenu.PAINEL) ? ItemMenu.PAINEL : null);
    }

    public StringProperty usuarioProperty() {
        return usuario;
    }

    public StringProperty barragemProperty() {
        return barragem;
    }

    /** Barragem de teste (UAT): o cabeçalho mostra a marca "TESTE". */
    public BooleanProperty barragemTesteProperty() {
        return barragemTeste;
    }

    public ObservableList<ItemMenu> itens() {
        return itens;
    }

    public ObjectProperty<ItemMenu> selecionadoProperty() {
        return selecionado;
    }
}
