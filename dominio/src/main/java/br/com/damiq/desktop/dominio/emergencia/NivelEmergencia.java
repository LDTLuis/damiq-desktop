package br.com.damiq.desktop.dominio.emergencia;

/**
 * Nível de resposta do PAE numa emergência (o nível 0, normal, não abre emergência). Nos níveis 2 e 3 o PAE exige
 * as declarações de início e de encerramento (Res. ANA, art. 28, VI); no verde, só a mensagem de notificação.
 */
public enum NivelEmergencia {
    VERDE(1, "Nível 1 – verde"),
    AMARELO(2, "Nível 2 – amarelo"),
    VERMELHO(3, "Nível 3 – vermelho");

    private final int numero;
    private final String rotulo;

    NivelEmergencia(int numero, String rotulo) {
        this.numero = numero;
        this.rotulo = rotulo;
    }

    public int numero() {
        return numero;
    }

    /** Ex.: "Nível 2 – amarelo". */
    public String rotulo() {
        return rotulo;
    }

    /** Se o PAE exige as declarações de início e de encerramento neste nível. */
    public boolean exigeDeclaracao() {
        return numero >= 2;
    }

    /** @throws IllegalArgumentException se o número não for 1, 2 ou 3 */
    public static NivelEmergencia de(int numero) {
        for (var nivel : values()) {
            if (nivel.numero == numero) {
                return nivel;
            }
        }
        throw new IllegalArgumentException("nível de emergência deve ser 1, 2 ou 3: " + numero);
    }
}
