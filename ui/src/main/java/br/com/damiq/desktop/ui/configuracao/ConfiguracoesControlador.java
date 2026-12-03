package br.com.damiq.desktop.ui.configuracao;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.Tema;
import javafx.fxml.FXML;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;

/** Configurações › Aparência: tema escuro (padrão) ou claro, aplicado na hora e guardado neste aparelho. */
public final class ConfiguracoesControlador {

    private final Navegador navegador;

    @FXML
    private ToggleGroup grupoTema;

    @FXML
    private RadioButton opcaoEscuro;

    @FXML
    private RadioButton opcaoClaro;

    public ConfiguracoesControlador(Navegador navegador) {
        this.navegador = Validacao.obrigatorio(navegador, "navegador");
    }

    @FXML
    private void initialize() {
        opcaoEscuro.setUserData(Tema.ESCURO);
        opcaoClaro.setUserData(Tema.CLARO);
        grupoTema.selectToggle(navegador.temaProperty().get() == Tema.CLARO ? opcaoClaro : opcaoEscuro);
        grupoTema.selectedToggleProperty().addListener((obs, antes, agora) -> {
            if (agora == null) {
                grupoTema.selectToggle(antes);
                return;
            }
            navegador.aplicarTema((Tema) agora.getUserData());
        });
    }
}
