package br.com.damiq.desktop.ui.comum;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class FormatosTest {

    private final Formatos formatos = new Formatos();

    @Test
    void dataHoraNoFusoDeSaoPaulo() {
        // o back trabalha em UTC; a tela mostra o horário de Brasília
        assertEquals("02/12/2026 14:30", formatos.dataHora(Instant.parse("2026-12-02T17:30:00Z")));
        assertEquals("02/12/2026 14:30", formatos.dataHora(OffsetDateTime.parse("2026-12-02T17:30:00Z")));
        assertEquals("02/12 14:30", formatos.dataHoraCurta(Instant.parse("2026-12-02T17:30:00Z")));
        // 01:30 UTC ainda é dia 01 em Brasília
        assertEquals("01/12", formatos.dia(Instant.parse("2026-12-02T01:30:00Z")));
        assertEquals("", formatos.dataHora((Instant) null));
    }

    @Test
    void numerosNoFormatoBrasileiro() {
        assertEquals("1.234,5", formatos.numero(1234.5));
        assertEquals("215,82 kPa", formatos.valor(215.8249, "kPa"));
        assertEquals("12", formatos.valor(12, " "));
    }

    @Test
    void rotulos() {
        assertEquals("Crítico", formatos.severidade(Severidade.CRITICO));
        assertEquals("Normal", formatos.severidade(Severidade.OK));
        assertEquals("Pressão", formatos.tipoMedicao(TipoMedicao.PRESSAO));
        assertEquals("Técnico de campo", formatos.perfil(Perfil.TECNICO_CAMPO));
        assertEquals("Nível 0 – normal", formatos.nivelResposta(0));
        assertEquals("Nível 2 – amarelo", formatos.nivelResposta(2));
        assertEquals("severidade-alerta", Formatos.estilo(Severidade.ALERTA));
    }
}
