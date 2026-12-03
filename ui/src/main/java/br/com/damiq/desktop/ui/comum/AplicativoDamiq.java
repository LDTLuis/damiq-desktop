package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import java.io.IOException;
import java.util.List;
import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aplicativo JavaFX. A {@code inicializacao} sobe o back (banco, cadastros, motor) e só então chama
 * {@link #abrir(Navegador, Runnable)}, que abre a janela na tela Entrar e só retorna quando ela fecha.
 */
public final class AplicativoDamiq extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(AplicativoDamiq.class);

    /** IBM Plex (licença OFL, em {@code fontes/OFL.txt}): Sans na interface, Mono em números, códigos e datas. */
    private static final List<String> FONTES = List.of(
            "IBMPlexSans-Regular.ttf", "IBMPlexSans-SemiBold.ttf", "IBMPlexSans-Bold.ttf",
            "IBMPlexMono-Regular.ttf", "IBMPlexMono-SemiBold.ttf");

    private static Navegador navegador;
    private static Runnable aoFechar = () -> {};

    /**
     * Abre a janela e bloqueia até o usuário fechá-la.
     *
     * @param aoFechar executado quando a janela fecha (ex.: encerrar a sessão e as tarefas em segundo plano)
     */
    public static void abrir(Navegador navegador, Runnable aoFechar) {
        AplicativoDamiq.navegador = Validacao.obrigatorio(navegador, "navegador");
        AplicativoDamiq.aoFechar = Validacao.obrigatorio(aoFechar, "ação ao fechar");
        Application.launch(AplicativoDamiq.class);
    }

    @Override
    public void start(Stage janela) {
        carregarFontes();
        janela.setTitle("DAMIQ Desktop");
        navegador.iniciar(janela);
        navegador.irParaEntrar();
        janela.show();
    }

    @Override
    public void stop() {
        aoFechar.run();
    }

    private static void carregarFontes() {
        for (var arquivo : FONTES) {
            try (var fonte = AplicativoDamiq.class.getResourceAsStream("/br/com/damiq/desktop/ui/fontes/" + arquivo)) {
                var carregada = fonte == null ? null : Font.loadFont(fonte, 13);
                if (carregada == null) {
                    LOG.warn("Fonte {} não carregada; a interface usa a fonte do sistema", arquivo);
                } else {
                    LOG.debug("Fonte {} carregada: família {}", arquivo, carregada.getFamily());
                }
            } catch (IOException e) {
                LOG.warn("Fonte {} não carregada: {}", arquivo, e.getMessage());
            }
        }
    }
}
