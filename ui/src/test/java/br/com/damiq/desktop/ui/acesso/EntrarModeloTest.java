package br.com.damiq.desktop.ui.acesso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException;
import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException.Motivo;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.ui.Exemplos;
import org.junit.jupiter.api.Test;

class EntrarModeloTest {

    private final EntrarModelo modelo = new EntrarModelo();

    @Test
    void soEntraComLoginESenhaPreenchidos() {
        assertFalse(modelo.podeEntrar().get());

        modelo.loginProperty().set("  eng.demo ");
        assertFalse(modelo.podeEntrar().get());

        modelo.senhaPreenchidaProperty().set(true);
        assertTrue(modelo.podeEntrar().get());
        assertEquals("eng.demo", modelo.login());

        modelo.iniciarTentativa();
        assertFalse(modelo.podeEntrar().get(), "não deixa clicar duas vezes enquanto confere");
    }

    @Test
    void mensagensPeloMotivoDaRecusa() {
        modelo.iniciarTentativa();
        modelo.recusada(new EntradaRecusadaException(Motivo.CREDENCIAIS_INVALIDAS, "x"));
        assertEquals("Login ou senha incorretos", modelo.mensagemProperty().get());
        assertFalse(modelo.ocupadoProperty().get());

        modelo.recusada(new EntradaRecusadaException(Motivo.BLOQUEADO, "x"));
        assertEquals("Usuário bloqueado; procure o administrador", modelo.mensagemProperty().get());

        modelo.recusada(new EntradaRecusadaException(Motivo.BARRAGEM_INDISPONIVEL, "x"));
        assertEquals("A barragem deste usuário não está mais cadastrada; procure o administrador",
                modelo.mensagemProperty().get());

        modelo.iniciarTentativa();
        assertEquals("", modelo.mensagemProperty().get(), "nova tentativa limpa a mensagem");
    }

    @Test
    void trocaDeSenhaPendenteVaiParaATelaDeTroca() {
        var comTroca = Exemplos.usuario(Perfil.TECNICO_CAMPO, true, PermissoesIndividuais.NENHUMA);

        assertEquals(EntrarModelo.Destino.TROCAR_SENHA, modelo.entrou(comTroca));
        assertEquals(EntrarModelo.Destino.PRINCIPAL, modelo.entrou(Exemplos.usuario(Perfil.ENGENHEIRO)));
    }
}
