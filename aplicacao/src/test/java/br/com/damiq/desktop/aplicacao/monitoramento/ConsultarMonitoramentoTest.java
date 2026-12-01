package br.com.damiq.desktop.aplicacao.monitoramento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.emergencia.Emergencia;
import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias;
import br.com.damiq.desktop.aplicacao.medicao.OrigemLeituras;
import br.com.damiq.desktop.aplicacao.medicao.RepositorioMedicoes;
import br.com.damiq.desktop.aplicacao.notificacao.Notificacao;
import br.com.damiq.desktop.aplicacao.notificacao.RepositorioNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.CategoriaAlerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.alerta.TipoAlerta;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.instrumento.Instrumento;
import br.com.damiq.desktop.dominio.medicao.Medicao;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ConsultarMonitoramentoTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final CodigoInstrumento PZ_01 = new CodigoInstrumento("PZ-01");
    private static final CodigoInstrumento NV_01 = new CodigoInstrumento("NV-01");
    private static final OffsetDateTime T12 = OffsetDateTime.parse("2026-09-29T12:00:00-03:00");
    private static final Periodo SETEMBRO =
            new Periodo(Instant.parse("2026-09-01T00:00:00Z"), Instant.parse("2026-10-01T00:00:00Z"));

    private final RepositorioMonitoramento monitoramento = mock(RepositorioMonitoramento.class);
    private final RepositorioMedicoes medicoes = mock(RepositorioMedicoes.class);
    private final RepositorioNotificacoes notificacoes = mock(RepositorioNotificacoes.class);
    private final RepositorioEmergencias emergencias = mock(RepositorioEmergencias.class);
    private final ConsultarMonitoramento consultar =
            consultarComo(AcessoDeTeste.conectado("tecnico", JOAO_LEITE, Perfil.TECNICO_CAMPO));

    private ConsultarMonitoramento consultarComo(ControleAcesso controle) {
        return new ConsultarMonitoramento(monitoramento, medicoes, notificacoes, emergencias, controle);
    }

    private static Alerta alerta(CodigoInstrumento instrumento, Severidade severidade, boolean suspeita) {
        return new Alerta(TipoAlerta.LIMITE, CategoriaAlerta.SEGURANCA, instrumento, severidade, T12.minusHours(1), T12,
                2, 250, "kPa", 215.82, "acima", suspeita, instrumento + " acima do limite", new VersaoConfiguracao("21"));
    }

    private static Notificacao aberta(long id, CodigoInstrumento instrumento, Severidade severidade) {
        var em = Instant.parse("2026-09-29T15:00:00Z");
        return new Notificacao(id, JOAO_LEITE, instrumento, TipoAlerta.LIMITE, CategoriaAlerta.SEGURANCA, severidade,
                "mensagem", false, 2, 1, em, em, null);
    }

    @Test
    void situacaoJuntaUltimaLeituraAlertaEmAndamentoENotificacoes() {
        var pz01 = new Medicao(PZ_01, TipoMedicao.PRESSAO, T12, 250);
        var nv01 = new Medicao(NV_01, TipoMedicao.NIVEL, T12, 12.5);
        when(medicoes.ultimas(JOAO_LEITE, 1)).thenReturn(List.of(pz01, nv01));
        when(monitoramento.alertasEmAndamento(JOAO_LEITE)).thenReturn(List.of(
                alerta(PZ_01, Severidade.AVISO, false), alerta(PZ_01, Severidade.ALERTA, true)));
        when(notificacoes.abertas(JOAO_LEITE)).thenReturn(List.of(
                aberta(1, PZ_01, Severidade.ALERTA), aberta(2, NV_01, Severidade.AVISO), aberta(3, PZ_01, Severidade.AVISO)));
        var processamento = new UltimoProcessamento(Instant.parse("2026-09-30T02:00:00Z"), OrigemLeituras.IMPORTACAO,
                "campo.csv", Severidade.ALERTA, Severidade.OK, 2);
        when(monitoramento.ultimoProcessamento(JOAO_LEITE)).thenReturn(Optional.of(processamento));
        var emergencia = new Emergencia(3, JOAO_LEITE, NivelEmergencia.AMARELO, "PZ-01 acima do limite", null, 1L,
                Instant.parse("2026-09-30T02:10:00Z"), "eng", null, null, null, null);
        when(emergencias.aberta(JOAO_LEITE)).thenReturn(Optional.of(emergencia));

        var situacao = consultar.situacao(JOAO_LEITE);

        assertEquals(processamento, situacao.ultimoProcessamentoOpcional().orElseThrow());
        assertEquals(emergencia, situacao.emergenciaAbertaOpcional().orElseThrow());
        // pelo código: NV-01 antes de PZ-01
        var nivel = situacao.instrumentos().get(0);
        assertEquals(new Instrumento(NV_01, TipoMedicao.NIVEL), nivel.instrumento());
        assertEquals(Severidade.OK, nivel.severidadeAtual());
        assertEquals(Severidade.AVISO, nivel.notificacaoAberta());
        var piezometro = situacao.instrumentos().get(1);
        assertEquals(pz01, piezometro.ultimaLeitura());
        assertEquals(Severidade.ALERTA, piezometro.severidadeAtual());
        assertTrue(piezometro.leituraSuspeita());
        assertEquals(Severidade.ALERTA, piezometro.notificacaoAberta());
        assertEquals(Map.of(Severidade.ALERTA, 1, Severidade.AVISO, 2), situacao.notificacoesAbertas());
        assertEquals(Severidade.ALERTA, situacao.severidadeGeral());
    }

    @Test
    void barragemSemLeituras() {
        when(medicoes.ultimas(JOAO_LEITE, 1)).thenReturn(List.of());
        when(monitoramento.ultimoProcessamento(JOAO_LEITE)).thenReturn(Optional.empty());

        var situacao = consultar.situacao(JOAO_LEITE);

        assertTrue(situacao.ultimoProcessamentoOpcional().isEmpty());
        assertTrue(situacao.emergenciaAbertaOpcional().isEmpty());
        assertTrue(situacao.instrumentos().isEmpty());
        assertTrue(situacao.notificacoesAbertas().isEmpty());
        assertEquals(Severidade.OK, situacao.severidadeGeral());
    }

    @Test
    void serieDoInstrumento() {
        var pontos = List.of(new PontoSerie(T12, 250, List.of()));
        var alertas = List.of(alerta(PZ_01, Severidade.ALERTA, false));
        when(monitoramento.tipo(JOAO_LEITE, PZ_01)).thenReturn(Optional.of(TipoMedicao.PRESSAO));
        when(monitoramento.pontos(JOAO_LEITE, PZ_01, SETEMBRO)).thenReturn(pontos);
        when(monitoramento.lacunas(JOAO_LEITE, PZ_01, SETEMBRO)).thenReturn(List.of());
        when(monitoramento.alertas(JOAO_LEITE, PZ_01, SETEMBRO)).thenReturn(alertas);

        var serie = consultar.serie(JOAO_LEITE, PZ_01, SETEMBRO);

        assertEquals(new SerieInstrumento(new Instrumento(PZ_01, TipoMedicao.PRESSAO), SETEMBRO, pontos, List.of(),
                alertas), serie);
    }

    @Test
    void serieDeInstrumentoSemLeituras() {
        when(monitoramento.tipo(JOAO_LEITE, PZ_01)).thenReturn(Optional.empty());

        var falha = assertThrows(IllegalArgumentException.class, () -> consultar.serie(JOAO_LEITE, PZ_01, SETEMBRO));

        assertTrue(falha.getMessage().contains("PZ-01"), falha.getMessage());
    }

    @Test
    void historicoDeAlertasDoMaisRecente() {
        var antigo = alerta(PZ_01, Severidade.AVISO, false);
        var recente = alerta(NV_01, Severidade.ALERTA, false);
        when(monitoramento.alertas(JOAO_LEITE, null, SETEMBRO)).thenReturn(List.of(antigo, recente));

        assertEquals(List.of(recente, antigo), consultar.alertas(JOAO_LEITE, SETEMBRO));
    }

    @Test
    void soNaBarragemDoUsuario() {
        var outra = new BarragemId("serra-mesa");
        var semNinguem = consultarComo(AcessoDeTeste.semNinguem());

        assertThrows(AcessoNegadoException.class, () -> consultar.situacao(outra));
        assertThrows(AcessoNegadoException.class, () -> consultar.serie(outra, PZ_01, SETEMBRO));
        assertThrows(AcessoNegadoException.class, () -> consultar.alertas(outra, SETEMBRO));
        assertThrows(AcessoNegadoException.class, () -> semNinguem.situacao(JOAO_LEITE));
        verifyNoInteractions(monitoramento, medicoes, notificacoes, emergencias);
    }

    @Test
    void periodoComFimDepoisDoInicio() {
        var instante = Instant.parse("2026-09-01T00:00:00Z");

        assertThrows(IllegalArgumentException.class, () -> new Periodo(instante, instante));
        assertFalse(SETEMBRO.fim().isBefore(SETEMBRO.inicio()));
    }
}
