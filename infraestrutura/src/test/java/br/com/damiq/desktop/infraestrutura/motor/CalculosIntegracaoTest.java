package br.com.damiq.desktop.infraestrutura.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.motor.DescricaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.EntradasInvalidasException;
import br.com.damiq.desktop.aplicacao.motor.MensagemMotor;
import br.com.damiq.desktop.aplicacao.motor.RequisicaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.configuracao.Configuracao;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code listar_calculos} e {@code calcular} com o motor real (ver {@link MotorInstalado}). */
class CalculosIntegracaoTest {

    private static MotorCalculoProcessBuilder motor;

    @TempDir
    Path diretorio;

    @BeforeAll
    static void localizarMotor() {
        motor = MotorInstalado.exigir();
    }

    private static Map<String, ValorEntrada> piping() {
        var entradas = new LinkedHashMap<String, ValorEntrada>();
        entradas.put("perda_carga_total", ValorEntrada.Numero.de(10));
        entradas.put("n_d", ValorEntrada.Numero.de(12));
        entradas.put("comprimento_celula", new ValorEntrada.Numero(150, "cm"));
        entradas.put("gama_sat", ValorEntrada.Numero.de(20));
        return entradas;
    }

    @Test
    void catalogoDescreveOsCamposDeCadaCalculo() {
        var catalogo = motor.listarCalculos();

        assertEquals(32, catalogo.size());
        var piping = catalogo.stream().filter(c -> c.id().equals("percolacao.piping")).findFirst().orElseThrow();
        assertEquals("percolacao", piping.modulo());
        var gamaW = piping.entradas().stream().filter(e -> e.nome().equals("gama_w")).findFirst().orElseThrow();
        assertEquals(DescricaoCalculo.TipoCampo.NUMERO, gamaW.tipo());
        assertEquals("kN/m3", gamaW.unidade());
        assertEquals(9.81, gamaW.padrao());
        assertEquals(List.of(new DescricaoCalculo.Limite("fs_min_piping",
                "FS mínimo contra areia movediça/piping (i_crit / i_saída)", 1.5)), piping.limites());

        var curva = catalogo.stream().filter(c -> c.id().equals("hidrologia.curva_cota_volume")).findFirst().orElseThrow();
        var pontos = curva.entradas().getFirst();
        assertEquals(DescricaoCalculo.TipoCampo.TABELA, pontos.tipo());
        assertEquals(2, pontos.minLinhas());
        assertEquals(List.of("cota", "area"), pontos.colunas().stream().map(DescricaoCalculo.Campo::nome).toList());
    }

    @Test
    void criterioDaConfiguracaoDaBarragem() {
        var configuracao = new Configuracao(new VersaoConfiguracao("21"),
                "{\"versao\": 21, \"limites_calculo\": {\"fs_min_piping\": 2}}");

        var resultado = motor.calcular(new RequisicaoCalculo("percolacao.piping", piping(), configuracao, null));

        assertEquals("21", resultado.versaoConfiguracao());
        assertEquals(Severidade.ALERTA, resultado.status());
        var fs = resultado.resultados().getLast();
        assertEquals("percolacao.piping.fs", fs.id());
        assertEquals(2.0, fs.limite());
        assertEquals(1.87, fs.valor(), 0.01);
        assertTrue(resultado.memoria().premissas().contains("fs_min_piping = 2 (configuração da Central)"),
                resultado.memoria().premissas().toString());
        assertTrue(resultado.memoria().conclusoes().getFirst().startsWith("FS = 1,87 < 2"));
        assertEquals("Δh = h / N_D", resultado.memoria().passos().getFirst().formula());
        // 150 cm convertidos para a unidade padrão; gama_w entra pelo padrão
        assertEquals(new ValorEntrada.Numero(1.5, "m"), resultado.entradas().get("comprimento_celula"));
        assertEquals(new ValorEntrada.Numero(9.81, "kN/m3"), resultado.entradas().get("gama_w"));
    }

    @Test
    void semConfiguracaoValemOsPadroes() {
        var resultado = motor.calcular(new RequisicaoCalculo("percolacao.piping", piping(), null, null));

        assertNull(resultado.versaoConfiguracao());
        assertEquals(Severidade.OK, resultado.status());
        assertEquals(1.5, resultado.resultados().getLast().limite());
    }

    @Test
    void graficoComTabelaNasEntradas() throws java.io.IOException {
        var pontos = new ValorEntrada.Tabela(List.of(
                Map.of("cota", ValorEntrada.Numero.de(100), "area", ValorEntrada.Numero.de(0)),
                Map.of("cota", ValorEntrada.Numero.de(101), "area", new ValorEntrada.Numero(0.5, "ha")),
                Map.of("cota", ValorEntrada.Numero.de(102), "area", ValorEntrada.Numero.de(12000))));

        var resultado = motor.calcular(
                new RequisicaoCalculo("hidrologia.curva_cota_volume", Map.of("pontos", pontos), null, diretorio));

        assertEquals(11000.0, resultado.resultados().getFirst().valor());
        var grafico = resultado.graficos().getFirst();
        assertEquals("curva_cota_area_volume", grafico.tipo());
        assertTrue(Files.size(grafico.arquivo()) > 0);
        assertTrue(grafico.arquivo().startsWith(diretorio.toAbsolutePath()), grafico.arquivo().toString());
        var tabela = resultado.memoria().tabelas().getFirst();
        assertEquals(3, tabela.linhas().size());
        assertEquals("5000.0", tabela.linhas().get(1).get(1));
        var convertidas = (ValorEntrada.Tabela) resultado.entradas().get("pontos");
        assertEquals(ValorEntrada.Numero.de(5000), convertidas.linhas().get(1).get("area"));
    }

    @Test
    void umErroPorCampo() {
        var entradas = piping();
        entradas.put("perda_carga_total", ValorEntrada.Numero.de(-1));
        entradas.put("comprimento_celula", new ValorEntrada.Numero(1, "kg"));
        entradas.remove("gama_sat");

        var falha = assertThrows(EntradasInvalidasException.class,
                () -> motor.calcular(new RequisicaoCalculo("percolacao.piping", entradas, null, null)));

        assertEquals(List.of("comprimento_celula", "gama_sat", "perda_carga_total"),
                falha.erros().stream().map(MensagemMotor::campo).sorted().toList());
        assertEquals(List.of("CALCULO_DESCONHECIDO"), assertThrows(EntradasInvalidasException.class,
                () -> motor.calcular(new RequisicaoCalculo("nao.existe", Map.of(), null, null)))
                .erros().stream().map(MensagemMotor::codigo).toList());
    }

    @Test
    void oQueFicaGravadoVoltaIgual() {
        var resultado = motor.calcular(new RequisicaoCalculo("percolacao.piping", piping(), null, null));

        var gravado = ContratoCalculo.json(resultado).toString();

        assertEquals(resultado, ContratoCalculo.resultado(ContratoCalculo.JSON.readTree(gravado)));
        assertEquals(piping(), ContratoCalculo.entradas(ContratoCalculo.JSON.readTree(
                ContratoCalculo.entradas(piping()).toString())));
    }
}
