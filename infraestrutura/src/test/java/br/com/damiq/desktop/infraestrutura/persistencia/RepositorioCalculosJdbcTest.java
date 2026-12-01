package br.com.damiq.desktop.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Gravação e consulta dos cálculos de engenharia contra um SQLite temporário. */
class RepositorioCalculosJdbcTest {

    private static final BarragemId REAL = new BarragemId("joao-leite");
    private static final BarragemId DE_TESTE = new BarragemId("uat");
    private static final Instant T1 = Instant.parse("2026-11-30T14:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-30T15:00:00Z");

    @TempDir
    Path diretorio;

    private DataSource banco;
    private RepositorioCalculosJdbc calculos;

    @BeforeEach
    void abrir() {
        banco = BancoDados.abrir(diretorio.resolve("damiq.db"));
        var barragens = new RepositorioBarragensJdbc(banco, AutoriaDeTeste.SISTEMA);
        barragens.salvar(new Barragem(REAL, "João Leite"));
        barragens.salvar(new Barragem(DE_TESTE, "Barragem de UAT", true));
        calculos = new RepositorioCalculosJdbc(banco, AutoriaDeTeste.em(T2));
    }

    private ResultadoCalculo curva(Path imagem) {
        var tabela = new ValorEntrada.Tabela(List.of(
                Map.of("cota", ValorEntrada.Numero.de(100), "area", ValorEntrada.Numero.de(0)),
                Map.of("cota", ValorEntrada.Numero.de(101), "area", ValorEntrada.Numero.de(5000))));
        var memoria = new ResultadoCalculo.Memoria(
                List.of(new ResultadoCalculo.Passo("Volume", "Vn = (Sn + Sn−1)/2 · Δh", "V = 2500 m³", 2500.0, "m3")),
                List.of(), List.of(),
                List.of(new ResultadoCalculo.Tabela("Volume entre curvas",
                        List.of(new ResultadoCalculo.Coluna("cota", "m")), List.of(List.of("100.0"), List.of("101.0")))));
        return new ResultadoCalculo("hidrologia.curva_cota_volume", "Curva cota–área–volume", "AP, Nota 03",
                Map.of("pontos", tabela),
                List.of(new ResultadoCalculo.Item("hidrologia.curva_cota_volume.volume_total", "Volume total", 2500.0,
                        "m3", Severidade.OK, null, List.of(), "AP, Nota 03", null)),
                memoria, Severidade.OK,
                imagem == null ? List.of() : List.of(new ResultadoCalculo.Grafico("curva_cota_area_volume", imagem)),
                null);
    }

    private static ResultadoCalculo piping() {
        return new ResultadoCalculo("percolacao.piping", "Piping", "AP, Nota 11",
                Map.of("comprimento_celula", new ValorEntrada.Numero(1.5, "m")),
                List.of(new ResultadoCalculo.Item("percolacao.piping.fs", "FS", 1.87, "-", Severidade.ALERTA, 2.0,
                        List.of("fs_min_piping = 2 (configuração da Central)"), "AP, Nota 11", null)),
                new ResultadoCalculo.Memoria(List.of(), List.of(), List.of("FS = 1,87 < 2: não atende."), List.of()),
                Severidade.ALERTA, List.of(), "21");
    }

    @Test
    void gravaEDevolveOCalculoCompleto() {
        var imagem = diretorio.resolve("curva.png").toAbsolutePath();
        var entradas = Map.<String, ValorEntrada>of("pontos", new ValorEntrada.Tabela(List.of(
                Map.of("cota", ValorEntrada.Numero.de(100), "area", new ValorEntrada.Numero(0, "ha")))));
        var resultado = curva(imagem);

        var id = calculos.registrar(REAL, T1, entradas, resultado, "1.0.1");

        var gravado = calculos.buscar(REAL, id).orElseThrow();
        assertEquals(resultado, gravado.resultado());
        assertEquals(entradas, gravado.entradasInformadas());
        assertEquals(T1, gravado.executadoEm());
        assertEquals("sistema", gravado.executadoPor());
        assertEquals("1.0.1", gravado.versaoMotor());
        assertTrue(calculos.buscar(new BarragemId("outra"), id).isEmpty());
    }

    @Test
    void historicoDoMaisRecenteComGraficoEStatus() {
        var antigo = calculos.registrar(REAL, T1, Map.of(), curva(diretorio.resolve("c.png")), "1.0.1");
        var recente = calculos.registrar(REAL, T2, Map.of(), piping(), "1.0.1");
        calculos.registrar(DE_TESTE, T2, Map.of(), piping(), "1.0.1");

        assertEquals(List.of(
                new ResumoCalculo(recente, "percolacao.piping", "Piping", T2, "sistema", Severidade.ALERTA, false),
                new ResumoCalculo(antigo, "hidrologia.curva_cota_volume", "Curva cota–área–volume", T1, "sistema",
                        Severidade.OK, true)), calculos.listar(REAL));
    }

    @Test
    void calculoDeBarragemDeTesteEApagadoNaLimpeza() throws SQLException {
        var real = calculos.registrar(REAL, T1, Map.of(), piping(), "1.0.1");
        var deTeste = calculos.registrar(DE_TESTE, T1, Map.of(), piping(), "1.0.1");

        var apagados = new RepositorioDadosTesteJdbc(banco).apagarDadosDeTeste(DE_TESTE);

        assertEquals(1, apagados.get("calculo"));
        assertTrue(calculos.buscar(DE_TESTE, deTeste).isEmpty());
        assertTrue(calculos.buscar(REAL, real).isPresent());
        try (var conexao = banco.getConnection(); var comando = conexao.createStatement()) {
            var recusa = assertThrows(SQLException.class, () -> comando.executeUpdate("DELETE FROM calculo"));
            assertTrue(recusa.getMessage().contains("exclusão lógica"), recusa.getMessage());
            comando.executeUpdate("UPDATE calculo SET excluido_em = '2026-12-01T00:00:00.000Z'");
        }
        assertTrue(calculos.listar(REAL).isEmpty());
        assertFalse(calculos.buscar(REAL, real).isPresent());
    }
}
