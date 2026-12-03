package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Function;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Troca as telas na janela do aplicativo e aplica o tema (tokens de cor + estilo dos componentes). Os controladores
 * são criados pela fábrica recebida da {@code inicializacao} (o Spring entrega cada controlador com os seus casos de
 * uso); o {@code ui} não conhece o Spring.
 */
public final class Navegador {

    private static final String RAIZ = "/br/com/damiq/desktop/ui/";
    private static final String ESTILO_COMPONENTES = "estilos/damiq.css";

    private final Function<Class<?>, Object> fabricaControladores;
    private final PreferenciasInterface preferencias;
    private final ObjectProperty<Tema> tema = new SimpleObjectProperty<>();
    private Stage janela;

    /**
     * @param fabricaControladores cria o controlador de uma classe, com as dependências já entregues
     * @param preferencias onde o tema escolhido fica guardado para o próximo acesso
     */
    public Navegador(Function<Class<?>, Object> fabricaControladores, PreferenciasInterface preferencias) {
        this.fabricaControladores = Validacao.obrigatorio(fabricaControladores, "fábrica de controladores");
        this.preferencias = Validacao.obrigatorio(preferencias, "preferências");
        this.tema.set(preferencias.tema());
    }

    void iniciar(Stage janela) {
        this.janela = Validacao.obrigatorio(janela, "janela");
    }

    public Window janela() {
        return janela;
    }

    /** Tema em uso; a tela de Configurações observa e altera. */
    public ObjectProperty<Tema> temaProperty() {
        return tema;
    }

    /** Aplica o tema na tela aberta e o guarda para o próximo acesso. */
    public void aplicarTema(Tema novo) {
        tema.set(Validacao.obrigatorio(novo, "tema"));
        preferencias.guardarTema(novo);
        if (janela != null && janela.getScene() != null) {
            aplicarEstilos(janela.getScene());
        }
    }

    /** Tela de entrada; usada ao abrir o aplicativo e ao sair. */
    public void irParaEntrar() {
        mostrar("acesso/entrar.fxml", false);
    }

    /** Troca de senha: obrigatória logo depois de entrar, ou pedida pelo menu do usuário. */
    public void irParaTrocarSenha() {
        mostrar("acesso/trocar-senha.fxml", false);
    }

    /** Janela principal (barra de contexto, trilho de módulos, conteúdo e barra de status). */
    public void irParaPrincipal() {
        mostrar("principal/principal.fxml", true);
    }

    /**
     * Carrega uma visão FXML com o controlador criado pela fábrica.
     *
     * @param caminho relativo à pasta de recursos do {@code ui}, ex.: {@code "painel/painel.fxml"}
     */
    public Parent carregar(String caminho) {
        var recurso = Navegador.class.getResource(RAIZ + caminho);
        if (recurso == null) {
            throw new IllegalStateException("Visão não encontrada: " + caminho);
        }
        var carregador = new FXMLLoader(recurso);
        carregador.setControllerFactory(fabricaControladores::apply);
        try {
            return carregador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível carregar a visão " + caminho, e);
        }
    }

    private void mostrar(String caminho, boolean maximizada) {
        if (janela == null) {
            throw new IllegalStateException("A janela do aplicativo ainda não foi aberta");
        }
        var cena = new Scene(carregar(caminho));
        aplicarEstilos(cena);
        janela.setScene(cena);
        if (maximizada) {
            janela.setMinWidth(1024);
            janela.setMinHeight(680);
            janela.setMaximized(true);
        } else {
            janela.setMaximized(false);
            janela.setMinWidth(0);
            janela.setMinHeight(0);
            janela.sizeToScene();
            janela.centerOnScreen();
        }
    }

    /** Tokens do tema primeiro; os componentes usam as cores pelo nome (-d-fundo, -d-identidade...). */
    private void aplicarEstilos(Scene cena) {
        cena.getStylesheets().setAll(
                recurso(tema.get().folhaDeEstilo()),
                recurso(ESTILO_COMPONENTES));
    }

    private static String recurso(String caminho) {
        var url = Navegador.class.getResource(RAIZ + caminho);
        if (url == null) {
            throw new IllegalStateException("Folha de estilo não encontrada: " + caminho);
        }
        return url.toExternalForm();
    }
}
