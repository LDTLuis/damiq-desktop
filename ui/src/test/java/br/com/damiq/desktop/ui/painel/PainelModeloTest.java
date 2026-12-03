package br.com.damiq.desktop.ui.painel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.emergencia.Emergencia;
import br.com.damiq.desktop.aplicacao.importacao.ResultadoImportacao;
import br.com.damiq.desktop.aplicacao.medicao.OrigemLeituras;
import br.com.damiq.desktop.aplicacao.medicao.ResultadoProcessamento;
import br.com.damiq.desktop.aplicacao.monitoramento.EstadoInstrumento;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.monitoramento.PontoSerie;
import br.com.damiq.desktop.aplicacao.monitoramento.SerieInstrumento;
import br.com.damiq.desktop.aplicacao.monitoramento.SituacaoBarragem;
import br.com.damiq.desktop.aplicacao.monitoramento.UltimoProcessamento;
import br.com.damiq.desktop.aplicacao.motor.MedicaoProcessada;
import br.com.damiq.desktop.aplicacao.motor.Rejeicao;
import br.com.damiq.desktop.aplicacao.motor.ResultadoLote;
import br.com.damiq.desktop.dominio.alerta.NivelResposta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.instrumento.Instrumento;
import br.com.damiq.desktop.dominio.medicao.Lacuna;
import br.com.damiq.desktop.dominio.medicao.Medicao;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import br.com.damiq.desktop.ui.Exemplos;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PainelModeloTest {

    private final PainelModelo modelo = new PainelModelo(new Formatos());

    @Test
    void barragemSemLeituras() {
        modelo.aplicarSituacao(new SituacaoBarragem(Exemplos.BARRAGEM, null, null, List.of(), Map.of()));

        assertEquals("Sem processamento", modelo.nivelRespostaProperty().get());
        assertNull(modelo.nivelPaeProperty().get());
        assertEquals("– Sem dados", modelo.estadoBarragemProperty().get());
        assertEquals("estado-sem", modelo.estadoBarragemEstiloProperty().get());
        assertEquals("nenhuma leitura processada", modelo.estadoDadosProperty().get());
        assertEquals("—", modelo.ultimoProcessamentoProperty().get());
        assertEquals("nenhum instrumento com leitura", modelo.resumoInstrumentosProperty().get());
        assertTrue(modelo.instrumentos().isEmpty());
        assertEquals("", modelo.emergenciaProperty().get());
    }

    @Test
    void situacaoComAlerta() {
        var pz = new EstadoInstrumento(new Instrumento(Exemplos.PZ01, TipoMedicao.PRESSAO),
                new Medicao(Exemplos.PZ01, TipoMedicao.PRESSAO, OffsetDateTime.parse("2026-12-02T18:00:00-03:00"), 225.55),
                Severidade.ALERTA, false, Severidade.ALERTA);
        var nv01 = new CodigoInstrumento("NV-01");
        var nv = new EstadoInstrumento(new Instrumento(nv01, TipoMedicao.NIVEL),
                new Medicao(nv01, TipoMedicao.NIVEL, OffsetDateTime.parse("2026-12-02T18:00:00-03:00"), 746.32),
                Severidade.OK, true, Severidade.AVISO);
        var processamento = new UltimoProcessamento(Instant.parse("2026-12-03T03:08:00Z"), OrigemLeituras.IMPORTACAO,
                "2-subida-pressao-alerta.csv", Severidade.ALERTA, Severidade.AVISO, 2);
        var emergencia = new Emergencia(1, Exemplos.BARRAGEM, NivelEmergencia.AMARELO, "Pressão acima do limite", null, null,
                Instant.parse("2026-12-03T03:10:00Z"), "Fulana", null, null, null, null);

        modelo.aplicarSituacao(new SituacaoBarragem(Exemplos.BARRAGEM, processamento, emergencia, List.of(nv, pz),
                Map.of(Severidade.ALERTA, 1, Severidade.AVISO, 2)));

        assertEquals("Nível 2 – amarelo", modelo.nivelRespostaProperty().get());
        assertEquals(2, modelo.nivelPaeProperty().get());
        assertEquals("◆ Alerta", modelo.estadoBarragemProperty().get());
        assertEquals("estado-alerta", modelo.estadoBarragemEstiloProperty().get());
        assertEquals("dados: ▲ aviso", modelo.estadoDadosProperty().get());
        assertEquals("03/12/2026 00:08", modelo.ultimoProcessamentoProperty().get());
        assertEquals("2-subida-pressao-alerta.csv", modelo.origemProcessamentoProperty().get());
        assertEquals("2 com leitura · ordenados por código", modelo.resumoInstrumentosProperty().get());
        assertEquals(3, modelo.totalNotificacoes());
        assertEquals(0, modelo.notificacoesCriticasProperty().get());
        assertEquals(1, modelo.notificacoesAlertaProperty().get());
        assertEquals(2, modelo.notificacoesAvisoProperty().get());
        assertEquals("Emergência aberta: Nível 2 – amarelo desde 03/12/2026 00:10 — Pressão acima do limite",
                modelo.emergenciaProperty().get());

        assertEquals(List.of(
                new LinhaInstrumento("NV-01", "Nível", "746,32", "m", "02/12/2026 18:00", Severidade.AVISO,
                        "▲ Aviso · leitura suspeita", true),
                new LinhaInstrumento("PZ-01", "Pressão", "225,55", "kPa", "02/12/2026 18:00", Severidade.ALERTA,
                        "◆ Alerta", false)),
                modelo.instrumentos());
    }

    @Test
    void notificacoesAbertasMaisGravesPrimeiro() {
        var aviso = notificacao(1, Severidade.AVISO, "Leitura destoa", 1, "2026-12-03T03:08:00Z");
        var alerta = notificacao(2, Severidade.ALERTA, "Pressão acima do limite", 3, "2026-12-03T03:00:00Z");

        modelo.aplicarNotificacoes(List.of(aviso, alerta));

        assertEquals(List.of(
                new LinhaNotificacao(Severidade.ALERTA, "◆ Alerta", "PZ-01", "03/12 00:00",
                        "Pressão acima do limite (3 ocorrências)"),
                new LinhaNotificacao(Severidade.AVISO, "▲ Aviso", "PZ-01", "03/12 00:08", "Leitura destoa")),
                modelo.notificacoes());
    }

    @Test
    void ultimosCincoCalculosMaisRecentesPrimeiro() {
        var calculos = new java.util.ArrayList<br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo>();
        for (int i = 1; i <= 7; i++) {
            calculos.add(new br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo(i, "hidrologia.c" + i, "Cálculo " + i,
                    Instant.parse("2026-12-0" + i + "T12:00:00Z"), "eng.demo", Severidade.OK, false));
        }

        modelo.aplicarCalculos(calculos);

        assertEquals(PainelModelo.ULTIMOS_CALCULOS, modelo.calculos().size());
        assertEquals(new LinhaCalculo("07/12/2026 09:00", "Cálculo 7", Severidade.OK, "● Normal", "eng.demo"),
                modelo.calculos().getFirst());
        assertEquals("Cálculo 3", modelo.calculos().getLast().titulo());
    }

    @Test
    void painelRequerAtencaoRecolhe() {
        assertTrue(modelo.atencaoAbertaProperty().get(), "começa aberto");
        modelo.alternarAtencao();
        assertFalse(modelo.atencaoAbertaProperty().get());
        modelo.alternarAtencao();
        assertTrue(modelo.atencaoAbertaProperty().get());
    }

    private static br.com.damiq.desktop.aplicacao.notificacao.Notificacao notificacao(
            long id, Severidade severidade, String mensagem, int ocorrencias, String atualizada) {
        return new br.com.damiq.desktop.aplicacao.notificacao.Notificacao(id, Exemplos.BARRAGEM, Exemplos.PZ01,
                br.com.damiq.desktop.dominio.alerta.TipoAlerta.LIMITE, br.com.damiq.desktop.dominio.alerta.CategoriaAlerta.SEGURANCA,
                severidade, mensagem, false, 2, ocorrencias, Instant.parse("2026-12-02T12:00:00Z"), Instant.parse(atualizada),
                null);
    }

    @Test
    void periodoPadraoDe30DiasComSeletor() {
        var agora = Instant.parse("2026-12-03T12:00:00Z");

        assertEquals(new Periodo(agora.minus(Duration.ofDays(30)), agora), modelo.periodo(agora));
        assertEquals(List.of(7, 30, 90), PainelModelo.PERIODOS_DIAS);

        modelo.periodoDiasProperty().set(7);
        assertEquals(new Periodo(agora.minus(Duration.ofDays(7)), agora), modelo.periodo(agora));
    }

    @Test
    void serieComAlertasELimites() {
        var periodo = new Periodo(Instant.parse("2026-11-03T00:00:00Z"), Instant.parse("2026-12-03T00:00:00Z"));
        var pontos = List.of(
                ponto("2026-12-01T00:00:00-03:00", 168),
                ponto("2026-12-01T12:00:00-03:00", 184),
                ponto("2026-12-02T12:00:00-03:00", 218),
                ponto("2026-12-02T18:00:00-03:00", 226));
        var alertas = List.of(
                Exemplos.alertaLimite(Severidade.AVISO, 180, "2026-12-01T12:00:00-03:00", "2026-12-02T18:00:00-03:00"),
                Exemplos.alertaLimite(Severidade.ALERTA, 215, "2026-12-02T12:00:00-03:00", "2026-12-02T18:00:00-03:00"));
        var lacuna = new Lacuna(Exemplos.PZ01, OffsetDateTime.parse("2026-12-01T00:00:00-03:00"),
                OffsetDateTime.parse("2026-12-01T12:00:00-03:00"), Duration.ofHours(12));

        modelo.aplicarSerie(new SerieInstrumento(new Instrumento(Exemplos.PZ01, TipoMedicao.PRESSAO), periodo, pontos,
                List.of(lacuna), alertas));

        assertEquals("PZ-01 · pressão", modelo.tituloSerieProperty().get());
        assertEquals("kPa", modelo.unidadeSerieProperty().get());
        assertEquals(periodo, modelo.periodoSerieProperty().get());
        assertEquals(List.of(Severidade.OK, Severidade.AVISO, Severidade.ALERTA, Severidade.ALERTA),
                modelo.pontos().stream().map(PontoGrafico::severidade).toList());
        assertEquals(OffsetDateTime.parse("2026-12-01T00:00:00-03:00").toInstant().toEpochMilli(),
                modelo.pontos().getFirst().momento());
        assertEquals(List.of(
                new LimiteGrafico("Limite de aviso: 180 kPa", 180, Severidade.AVISO),
                new LimiteGrafico("Limite de alerta: 215 kPa", 215, Severidade.ALERTA)), modelo.limites());
        assertEquals("4 leituras · 2 alertas · 3 leituras em alerta · 1 lacuna", modelo.resumoSerieProperty().get());

        modelo.limparSerie();
        assertTrue(modelo.pontos().isEmpty());
        assertNull(modelo.periodoSerieProperty().get());
    }

    @Test
    void serieVazia() {
        var periodo = new Periodo(Instant.parse("2026-11-26T00:00:00Z"), Instant.parse("2026-12-03T00:00:00Z"));
        modelo.periodoDiasProperty().set(7);

        modelo.aplicarSerie(new SerieInstrumento(new Instrumento(Exemplos.PZ01, TipoMedicao.PRESSAO), periodo, List.of(),
                List.of(), List.of()));

        assertEquals("Sem leituras nos últimos 7 dias", modelo.resumoSerieProperty().get());
    }

    @Test
    void resumoDaImportacao() {
        var gravada = processada(226);
        var alerta = Exemplos.alertaLimite(Severidade.ALERTA, 215, "2026-12-02T12:00:00-03:00", "2026-12-02T18:00:00-03:00");
        var processamento = new ResultadoProcessamento(2, lote(), List.of(gravada, processada(218), processada(209)),
                List.of(), List.of(alerta));
        var resultado = new ResultadoImportacao("leituras.csv", processamento, List.of(
                new ResultadoImportacao.RejeicaoNaLinha(5, new Rejeicao(3, "VALOR_INVALIDO", "Valor não numérico: 'sem leitura'"))));

        var resumo = modelo.resumo(resultado);

        // MSG-15 e MSG-16
        assertEquals("Importação concluída: 3 leituras gravadas, 1 recusada e 0 já registradas", resumo.texto());
        assertEquals(List.of("Linha 5 — Valor não numérico: 'sem leitura'"), resumo.recusas());
        assertEquals("""
                Alertas gerados:
                • Alerta — PZ-01: PZ-01: pressão acima do limite (215.0 kPa)

                Leituras recusadas:
                Linha 5 — Valor não numérico: 'sem leitura'""", resumo.detalhes());
    }

    @Test
    void resumoDeReimportacao() {
        var processamento = new ResultadoProcessamento(3, lote(), List.of(), List.of(processada(1), processada(2)), List.of());

        var resumo = modelo.resumo(new ResultadoImportacao("leituras.csv", processamento, List.of()));

        assertEquals("Importação concluída: 0 leituras gravadas, 0 recusadas e 2 já registradas", resumo.texto());
        assertEquals("", resumo.detalhes());
    }

    @Test
    void operacaoEmAndamento() {
        modelo.iniciarOperacao("Processando leituras.csv no motor de cálculo…");
        assertTrue(modelo.ocupadoProperty().get());

        modelo.concluirOperacao();
        assertFalse(modelo.ocupadoProperty().get());
        assertEquals("", modelo.statusOperacaoProperty().get());
    }

    private static PontoSerie ponto(String momento, double valor) {
        return new PontoSerie(OffsetDateTime.parse(momento), valor, List.of());
    }

    private static MedicaoProcessada processada(double valor) {
        return new MedicaoProcessada(new Medicao(Exemplos.PZ01, TipoMedicao.PRESSAO,
                OffsetDateTime.parse("2026-12-02T18:00:00-03:00").plusMinutes((long) valor), valor), String.valueOf(valor), "kPa",
                List.of());
    }

    private static ResultadoLote lote() {
        return new ResultadoLote(new VersaoConfiguracao("1"), List.of(), List.of(), List.of(), List.of(), List.of(),
                Severidade.ALERTA, Severidade.OK, new NivelResposta(2, "amarelo", "Nível 2", "Alerta", List.of(), "PAE"),
                Map.of(), List.of());
    }
}
