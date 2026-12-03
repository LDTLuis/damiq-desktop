package br.com.damiq.desktop.ui.comum;

import java.util.Arrays;

/** Tema visual da interface (paleta Grafite + Turquesa). O escuro é o padrão. */
public enum Tema {
    ESCURO("Escuro", "estilos/tema-escuro.css"),
    CLARO("Claro", "estilos/tema-claro.css");

    public static final Tema PADRAO = ESCURO;

    private final String rotulo;
    private final String folhaDeEstilo;

    Tema(String rotulo, String folhaDeEstilo) {
        this.rotulo = rotulo;
        this.folhaDeEstilo = folhaDeEstilo;
    }

    public String rotulo() {
        return rotulo;
    }

    /** Caminho da folha com os tokens de cor, relativo aos recursos do {@code ui}. */
    public String folhaDeEstilo() {
        return folhaDeEstilo;
    }

    /** Tema guardado nas preferências; valor ausente ou desconhecido volta ao padrão. */
    public static Tema de(String nome) {
        return Arrays.stream(values()).filter(t -> t.name().equals(nome)).findFirst().orElse(PADRAO);
    }
}
