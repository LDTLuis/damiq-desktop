package br.com.damiq.desktop.ui.acesso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrocarSenhaModeloTest {

    private final TrocarSenhaModelo modelo = new TrocarSenhaModelo();

    @Test
    void confereCamposEConfirmacao() {
        assertEquals(Optional.of("Preencha a senha atual, a nova e a confirmação"),
                modelo.conferir("atual".toCharArray(), new char[0], "x".toCharArray()));
        assertEquals(Optional.of("A confirmação não confere com a senha nova"),
                modelo.conferir("atual".toCharArray(), "NovaSenha2026".toCharArray(), "NovaSenha2025".toCharArray()));
        assertEquals(Optional.empty(),
                modelo.conferir("atual".toCharArray(), "NovaSenha2026".toCharArray(), "NovaSenha2026".toCharArray()));
    }

    @Test
    void estadoDaTroca() {
        modelo.usuario("Fulana");
        assertEquals("Fulana, troque a senha antes de continuar", modelo.saudacaoProperty().get());

        modelo.camposPreenchidosProperty().set(true);
        assertTrue(modelo.podeTrocar().get());
        modelo.iniciarTroca();
        assertFalse(modelo.podeTrocar().get());

        modelo.recusada("A senha atual não confere");
        assertEquals("A senha atual não confere", modelo.mensagemProperty().get());
        assertTrue(modelo.podeTrocar().get());
    }
}
