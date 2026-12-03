package br.com.damiq.desktop.ui.comum;

import java.util.Optional;

/**
 * Estado técnico do aparelho para a barra de status, preenchido pela {@code inicializacao} ao subir o back (versão do
 * motor de cálculo ou motor indisponível).
 */
public final class EstadoAplicativo {

    private volatile String versaoMotor;

    public void motorDisponivel(String versao) {
        this.versaoMotor = versao;
    }

    public void motorIndisponivel() {
        this.versaoMotor = null;
    }

    /** Vazio se o motor não respondeu ao iniciar. */
    public Optional<String> versaoMotor() {
        return Optional.ofNullable(versaoMotor);
    }
}
