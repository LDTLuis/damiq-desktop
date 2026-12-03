package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import java.util.prefs.Preferences;

/**
 * Preferências da interface guardadas neste aparelho para o próximo acesso (hoje, só o tema). Não vão para o banco:
 * são do aparelho, não da barragem nem do usuário.
 */
public final class PreferenciasInterface {

    private static final String TEMA = "tema";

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
}
