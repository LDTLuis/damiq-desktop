package br.com.damiq.desktop.ui.comum;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.damiq.desktop.dominio.alerta.Severidade;
import java.util.prefs.Preferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TemaESituacaoTest {

    private final Preferences no = Preferences.userRoot().node("br/com/damiq/desktop/ui-teste-" + System.nanoTime());

    @AfterEach
    void limpar() throws Exception {
        no.removeNode();
    }

    @Test
    void temaPadraoEhOEscuro() {
        assertEquals(Tema.ESCURO, Tema.PADRAO);
        assertEquals(Tema.ESCURO, Tema.de(null));
        assertEquals(Tema.ESCURO, Tema.de("ROXO"));
        assertEquals(Tema.CLARO, Tema.de("CLARO"));
        assertEquals("estilos/tema-claro.css", Tema.CLARO.folhaDeEstilo());
    }

    @Test
    void temaFicaGuardadoNoAparelho() {
        var preferencias = new PreferenciasInterface(no);
        assertEquals(Tema.ESCURO, preferencias.tema(), "sem escolha, o escuro");

        preferencias.guardarTema(Tema.CLARO);

        assertEquals(Tema.CLARO, new PreferenciasInterface(no).tema());
    }

    @Test
    void barraDeStatusVisivelPorPadraoEEscondidaFicaGuardada() {
        var preferencias = new PreferenciasInterface(no);
        assertEquals(true, preferencias.barraStatusVisivel());

        preferencias.guardarBarraStatus(false);

        assertEquals(false, new PreferenciasInterface(no).barraStatusVisivel());
    }

    @Test
    void situacaoAtualParaABarraDeContextoEOTrilho() {
        var situacao = new SituacaoAtual();
        assertEquals("SEM PROCESSAMENTO", situacao.nivelPaeProperty().get());
        assertEquals("pae-sem", situacao.nivelPaeEstiloProperty().get());

        situacao.atualizar(2, 3, new Formatos());

        assertEquals("NÍVEL 2 – AMARELO", situacao.nivelPaeProperty().get());
        assertEquals("pae-2", situacao.nivelPaeEstiloProperty().get());
        assertEquals(3, situacao.notificacoesAbertasProperty().get());

        situacao.atualizar(0, 0, new Formatos());
        assertEquals("NÍVEL 0 – NORMAL", situacao.nivelPaeProperty().get());
    }

    @Test
    void simbolosDistinguemOEstadoSemDependerDaCor() {
        var formatos = new Formatos();
        assertEquals("●", Formatos.simbolo(Severidade.OK));
        assertEquals("▲", Formatos.simbolo(Severidade.AVISO));
        assertEquals("◆", Formatos.simbolo(Severidade.ALERTA));
        assertEquals("■", Formatos.simbolo(Severidade.CRITICO));
        assertEquals("◆ Alerta", formatos.estado(Severidade.ALERTA));
        assertEquals("horário de Brasília (UTC−03:00)", formatos.descricaoFuso());
    }

    @Test
    void estadoDoAplicativoParaABarraDeStatus() {
        var estado = new EstadoAplicativo();
        assertEquals(java.util.Optional.empty(), estado.versaoMotor());
        estado.motorDisponivel("1.0.1");
        assertEquals(java.util.Optional.of("1.0.1"), estado.versaoMotor());
        estado.motorIndisponivel();
        assertEquals(java.util.Optional.empty(), estado.versaoMotor());
    }
}
