package br.com.damiq.desktop.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.medicao.OrigemLeituras;
import br.com.damiq.desktop.aplicacao.medicao.RegistroProcessamento;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.monitoramento.PontoSerie;
import br.com.damiq.desktop.aplicacao.monitoramento.UltimoProcessamento;
import br.com.damiq.desktop.aplicacao.motor.MedicaoProcessada;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.CategoriaAlerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.alerta.TipoAlerta;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.configuracao.Configuracao;
import br.com.damiq.desktop.dominio.configuracao.OrigemConfiguracao;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.medicao.Lacuna;
import br.com.damiq.desktop.dominio.medicao.Medicao;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Consultas do dashboard contra um SQLite temporário, com dois processamentos gravados. */
class RepositorioMonitoramentoJdbcTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final VersaoConfiguracao V21 = new VersaoConfiguracao("21");
    private static final CodigoInstrumento PZ_01 = new CodigoInstrumento("PZ-01");
    private static final CodigoInstrumento NV_01 = new CodigoInstrumento("NV-01");
    private static final OffsetDateTime T08 = OffsetDateTime.parse("2026-09-29T08:00:00-03:00");
    private static final Instant PRIMEIRO = Instant.parse("2026-09-30T02:00:00Z");
    private static final Instant SEGUNDO = Instant.parse("2026-09-30T03:00:00Z");

    @TempDir
    Path diretorio;

    private DataSource banco;
    private RepositorioMonitoramentoJdbc monitoramento;

    private static MedicaoProcessada pz01(int hora, double kPa, String... flags) {
        return new MedicaoProcessada(new Medicao(PZ_01, TipoMedicao.PRESSAO, T08.plusHours(hora), kPa), null, null,
                List.of(flags));
    }

    private static Alerta alerta(int deHora, int ateHora, Severidade severidade, boolean suspeita) {
        return new Alerta(TipoAlerta.LIMITE, CategoriaAlerta.SEGURANCA, PZ_01, severidade, T08.plusHours(deHora),
                T08.plusHours(ateHora), ateHora - deHora + 1, 250, "kPa", 215.82, "acima", suspeita, "PZ-01 acima", V21);
    }

    private static RegistroProcessamento registro(Instant em, Severidade status, int nivel,
            List<MedicaoProcessada> medicoes, List<Lacuna> lacunas, List<Alerta> alertas) {
        return new RegistroProcessamento(JOAO_LEITE, V21, em, OrigemLeituras.DIGITACAO, null, status, Severidade.OK,
                nivel, medicoes.size(), 0, medicoes, List.of(), lacunas, alertas);
    }

    @BeforeEach
    void gravarDoisProcessamentos() {
        banco = BancoDados.abrir(diretorio.resolve("damiq.db"));
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.SISTEMA).salvar(new Barragem(JOAO_LEITE, "João Leite"));
        new RepositorioConfiguracoesJdbc(banco, AutoriaDeTeste.SISTEMA).ativar(JOAO_LEITE,
                new Configuracao(V21, "{\"versao\": 21}"), OrigemConfiguracao.ARQUIVO, Instant.now());
        var nivel = new MedicaoProcessada(new Medicao(NV_01, TipoMedicao.NIVEL, T08, 12.5), null, null, List.of());

        // 1º: PZ-01 às 8h, 9h e 13h (lacuna de 4 h) com alerta às 9h; NV-01 às 8h
        new RepositorioProcessamentosJdbc(banco, AutoriaDeTeste.em(PRIMEIRO)).registrar(registro(PRIMEIRO,
                Severidade.ALERTA, 2,
                List.of(pz01(0, 140), pz01(1, 230), pz01(5, 150), nivel),
                List.of(new Lacuna(PZ_01, T08.plusHours(1), T08.plusHours(5), Duration.ofHours(4))),
                List.of(alerta(1, 1, Severidade.ALERTA, false))));
        // 2º: PZ-01 às 14h e 15h, em alerta crítico com leitura suspeita
        new RepositorioProcessamentosJdbc(banco, AutoriaDeTeste.em(SEGUNDO)).registrar(registro(SEGUNDO,
                Severidade.CRITICO, 3,
                List.of(pz01(6, 240), pz01(7, 600, "FORA_FAIXA_PLAUSIVEL")),
                List.of(),
                List.of(alerta(6, 7, Severidade.CRITICO, true))));

        monitoramento = new RepositorioMonitoramentoJdbc(banco);
    }

    private static Periodo periodo(int deHora, int ateHora) {
        return new Periodo(T08.plusHours(deHora).toInstant(), T08.plusHours(ateHora).toInstant());
    }

    @Test
    void ultimoProcessamento() {
        assertEquals(Optional.of(new UltimoProcessamento(SEGUNDO, OrigemLeituras.DIGITACAO, null, Severidade.CRITICO,
                Severidade.OK, 3)), monitoramento.ultimoProcessamento(JOAO_LEITE));
        assertTrue(monitoramento.ultimoProcessamento(new BarragemId("outra")).isEmpty());
    }

    @Test
    void emAndamentoSaoOsAlertasQueTerminamNaUltimaLeitura() {
        var emAndamento = monitoramento.alertasEmAndamento(JOAO_LEITE);

        assertEquals(List.of(alerta(6, 7, Severidade.CRITICO, true)), emAndamento);
    }

    @Test
    void serieDoPeriodoComFusoEMarcacoes() {
        var pontos = monitoramento.pontos(JOAO_LEITE, PZ_01, periodo(1, 7));

        assertEquals(List.of(
                new PontoSerie(T08.plusHours(1), 230, List.of()),
                new PontoSerie(T08.plusHours(5), 150, List.of()),
                new PontoSerie(T08.plusHours(6), 240, List.of()),
                new PontoSerie(T08.plusHours(7), 600, List.of("FORA_FAIXA_PLAUSIVEL"))), pontos);
        assertEquals("-03:00", pontos.getFirst().momento().getOffset().getId());
        assertEquals(Optional.of(TipoMedicao.PRESSAO), monitoramento.tipo(JOAO_LEITE, PZ_01));
        assertTrue(monitoramento.tipo(JOAO_LEITE, new CodigoInstrumento("XX-99")).isEmpty());
    }

    @Test
    void lacunasEAlertasQueSobrepoemOPeriodo() {
        // das 10h às 11h: dentro da lacuna, sem leitura nem alerta
        var meio = periodo(2, 3);
        assertEquals(List.of(new Lacuna(PZ_01, T08.plusHours(1), T08.plusHours(5), Duration.ofHours(4))),
                monitoramento.lacunas(JOAO_LEITE, PZ_01, meio));
        assertTrue(monitoramento.alertas(JOAO_LEITE, PZ_01, meio).isEmpty());
        assertTrue(monitoramento.pontos(JOAO_LEITE, PZ_01, meio).isEmpty());

        assertEquals(List.of(Severidade.ALERTA, Severidade.CRITICO),
                monitoramento.alertas(JOAO_LEITE, null, periodo(0, 7)).stream().map(Alerta::severidade).toList());
        assertTrue(monitoramento.alertas(JOAO_LEITE, NV_01, periodo(0, 7)).isEmpty());
        assertTrue(monitoramento.lacunas(JOAO_LEITE, NV_01, periodo(0, 7)).isEmpty());
    }

    @Test
    void registrosExcluidosFicamDeFora() throws SQLException {
        try (var conexao = banco.getConnection(); var comando = conexao.createStatement()) {
            comando.executeUpdate("UPDATE alerta SET excluido_em = '2026-10-01T00:00:00.000Z' WHERE severidade = 'CRITICO'");
            comando.executeUpdate("UPDATE medicao SET excluido_em = '2026-10-01T00:00:00.000Z' WHERE valor = 600");
        }

        assertEquals(List.of(Severidade.ALERTA),
                monitoramento.alertas(JOAO_LEITE, null, periodo(0, 7)).stream().map(Alerta::severidade).toList());
        assertEquals(3, monitoramento.pontos(JOAO_LEITE, PZ_01, periodo(1, 7)).size());
        assertTrue(monitoramento.alertasEmAndamento(JOAO_LEITE).isEmpty());
    }
}
