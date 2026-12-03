package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Aplicativo JavaFX. A {@code inicializacao} sobe o back (banco, cadastros, motor) e só então chama
 * {@link #abrir(Navegador, Runnable)}, que abre a janela na tela Entrar e só retorna quando ela fecha.
 */
public final class AplicativoDamiq extends Application {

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
        janela.setTitle("DAMIQ Desktop");
        navegador.iniciar(janela);
        navegador.irParaEntrar();
        janela.show();
    }

    @Override
    public void stop() {
        aoFechar.run();
    }
}
