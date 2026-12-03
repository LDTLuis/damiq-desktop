package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import java.util.prefs.Preferences;

/**
 * Preferências da interface guardadas neste aparelho para o próximo acesso (tema e barra de status visível ou
 * escondida). Não vão para o banco:
 * são do aparelho, não da barragem nem do usuário.
 */
public final class PreferenciasInterface {

    private static final String TEMA = "tema";
    private static final String BARRA_STATUS = "barraStatusVisivel";

    private final Preferences no;

    public PreferenciasInterface(Preferences no) {
        this.no = Validacao.obrigatorio(no, "nó de preferências");
    }

    /** Preferências do usuário do sistema operacional, no nó do DAMIQ Desktop. */
    public static PreferenciasInterface doAparelho() {
        return new PreferenciasInterface(Preferences.userRoot().node("br/com/damiq/desktop/ui"));
    }

    public Tema tema() {
        return Tema.de(no.get(TEMA, Tema.PADRAO.name()));
    }

    public void guardarTema(Tema tema) {
        no.put(TEMA, Validacao.obrigatorio(tema, "tema").name());
    }

    /** Barra de status (rodapé) visível; aparece por padrão. */
    public boolean barraStatusVisivel() {
        return no.getBoolean(BARRA_STATUS, true);
    }

    public void guardarBarraStatus(boolean visivel) {
        no.putBoolean(BARRA_STATUS, visivel);
    }
}
