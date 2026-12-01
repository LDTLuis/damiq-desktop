package br.com.damiq.desktop.aplicacao.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.barragem.BarragemNaoCadastradaException;
import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.configuracao.RepositorioConfiguracoes;
import br.com.damiq.desktop.aplicacao.motor.DescricaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.EntradasInvalidasException;
import br.com.damiq.desktop.aplicacao.motor.InfoMotor;
import br.com.damiq.desktop.aplicacao.motor.MensagemMotor;
import br.com.damiq.desktop.aplicacao.motor.MotorCalculo;
import br.com.damiq.desktop.aplicacao.motor.RequisicaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.configuracao.Configuracao;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

/** {@link ExecutarCalculo}, {@link ConsultarCatalogoCalculos} e {@link ConsultarCalculos}. */
class CalculosTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final Instant AGORA = Instant.parse("2026-11-30T15:00:00Z");
    private static final Configuracao CONFIGURACAO =
            new Configuracao(new VersaoConfiguracao("21"), "{\"versao\": 21, \"limites_calculo\": {\"fs_min_piping\": 2}}");
    private static final Map<String, ValorEntrada> ENTRADAS = Map.of(
            "perda_carga_total", ValorEntrada.Numero.de(10),
            "comprimento_celula", new ValorEntrada.Numero(150, "cm"));

    @TempDir
    Path diretorio;

    private final MotorCalculo motor = mock(MotorCalculo.class);
    private final RepositorioBarragens barragens = mock(RepositorioBarragens.class);
    private final RepositorioConfiguracoes configuracoes = mock(RepositorioConfiguracoes.class);
    private final RepositorioCalculos calculos = mock(RepositorioCalculos.class);

    private ExecutarCalculo executarComo(ControleAcesso controle) {
        return new ExecutarCalculo(motor, barragens, configuracoes, calculos, controle, diretorio,
                Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private static ControleAcesso como(Perfil perfil) {
        return como(perfil, PermissoesIndividuais.NENHUMA);
    }

    private static ControleAcesso como(Perfil perfil, PermissoesIndividuais ajustes) {
        return AcessoDeTeste.conectado(AcessoDeTeste.usuario("ana", JOAO_LEITE, perfil, ajustes));
    }

    private static ResultadoCalculo resultado(List<ResultadoCalculo.Grafico> graficos) {
        var fs = new ResultadoCalculo.Item("percolacao.piping.fs", "FS contra areia movediça", 1.87, "-",
                Severidade.ALERTA, 2.0, List.of("fs_min_piping = 2 (configuração da Central)"), "AP, Nota 11", null);
        return new ResultadoCalculo("percolacao.piping", "Piping", "AP, Nota 11", Map.of(), List.of(fs),
                new ResultadoCalculo.Memoria(List.of(), List.of(), List.of(), List.of()), Severidade.ALERTA, graficos,
                "21");
    }

    @BeforeEach
    void barragemComConfiguracao() {
        when(barragens.buscar(JOAO_LEITE)).thenReturn(Optional.of(new Barragem(JOAO_LEITE, "João Leite")));
        when(configuracoes.vigente(JOAO_LEITE)).thenReturn(Optional.of(CONFIGURACAO));
        when(motor.info()).thenReturn(new InfoMotor("1.0.1", "1.0", List.of("calcular")));
        when(calculos.registrar(any(), any(), anyMap(), any(), anyString())).thenReturn(7L);
    }

    @Test
    void engenheiroCalculaComOsCriteriosDaBarragemEOCalculoFicaGravado() {
        var resultado = resultado(List.of());
        var pedido = ArgumentCaptor.forClass(RequisicaoCalculo.class);
        when(motor.calcular(pedido.capture())).thenReturn(resultado);

        var registrado = executarComo(como(Perfil.ENGENHEIRO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);

        assertEquals("percolacao.piping", pedido.getValue().calculo());
        assertEquals(CONFIGURACAO, pedido.getValue().configuracao());
        assertEquals(ENTRADAS, pedido.getValue().entradas());
        verify(calculos).registrar(JOAO_LEITE, AGORA, ENTRADAS, resultado, "1.0.1");
        assertEquals(new CalculoRegistrado(7, JOAO_LEITE, AGORA, "ana", ENTRADAS, resultado, "1.0.1"), registrado);
        // sem gráfico, a pasta reservada para ele é apagada
        assertFalse(Files.exists(pedido.getValue().diretorioGraficos()));
    }

    @Test
    void graficoFicaNaPastaDoCalculo() throws IOException {
        when(motor.calcular(any())).thenAnswer(chamada -> {
            RequisicaoCalculo pedido = chamada.getArgument(0);
            var imagem = Files.writeString(pedido.diretorioGraficos().resolve("curva.png"), "png");
            return resultado(List.of(new ResultadoCalculo.Grafico("curva_cota_area_volume", imagem)));
        });

        var registrado = executarComo(como(Perfil.ENGENHEIRO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);

        var imagem = registrado.resultado().graficos().getFirst().arquivo();
        assertTrue(Files.exists(imagem));
        assertTrue(imagem.startsWith(diretorio.resolve("joao-leite")), imagem.toString());
    }

    @Test
    void entradasRecusadasNaoGravamNadaNemDeixamPasta() throws IOException {
        var erro = new MensagemMotor("FORA_DO_INTERVALO", "deve ser > 0 m", "perda_carga_total");
        when(motor.calcular(any())).thenThrow(new EntradasInvalidasException("percolacao.piping", List.of(erro)));

        var falha = assertThrows(EntradasInvalidasException.class,
                () -> executarComo(como(Perfil.ENGENHEIRO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS));

        assertEquals(List.of(erro), falha.erros());
        verify(calculos, never()).registrar(any(), any(), anyMap(), any(), anyString());
        try (var pastas = Files.list(diretorio.resolve("joao-leite"))) {
            assertEquals(0, pastas.count());
        }
    }

    @Test
    void semConfiguracaoValemOsPadroesDoMotor() {
        when(configuracoes.vigente(JOAO_LEITE)).thenReturn(Optional.empty());
        var pedido = ArgumentCaptor.forClass(RequisicaoCalculo.class);
        when(motor.calcular(pedido.capture())).thenReturn(resultado(List.of()));

        executarComo(como(Perfil.ENGENHEIRO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);

        assertEquals(null, pedido.getValue().configuracao());
    }

    @Test
    void versaoDoMotorEConsultadaUmaVez() {
        when(motor.calcular(any())).thenReturn(resultado(List.of()));
        var executar = executarComo(como(Perfil.ENGENHEIRO));

        executar.executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);
        executar.executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);

        verify(motor, times(1)).info();
    }

    @Test
    void tecnicoSoCalculaComALiberacaoEQualquerUmPerdeAPermissaoRetirada() {
        when(motor.calcular(any())).thenReturn(resultado(List.of()));
        var retirada = PermissoesIndividuais.retirando(Permissao.EXECUTAR_CALCULOS);

        assertThrows(AcessoNegadoException.class,
                () -> executarComo(como(Perfil.TECNICO_CAMPO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS));
        assertThrows(AcessoNegadoException.class, () -> executarComo(como(Perfil.ENGENHEIRO, retirada))
                .executar(JOAO_LEITE, "percolacao.piping", ENTRADAS));
        assertThrows(AcessoNegadoException.class, () -> executarComo(como(Perfil.ADMINISTRADOR, retirada))
                .executar(JOAO_LEITE, "percolacao.piping", ENTRADAS));
        verify(motor, never()).calcular(any());

        executarComo(como(Perfil.TECNICO_CAMPO, PermissoesIndividuais.liberando(Permissao.EXECUTAR_CALCULOS)))
                .executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);
        executarComo(como(Perfil.ADMINISTRADOR)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS);
        verify(motor, times(2)).calcular(any());
    }

    @Test
    void soNaBarragemDoUsuarioEExistente() {
        var outra = new BarragemId("serra-mesa");
        assertThrows(AcessoNegadoException.class,
                () -> executarComo(como(Perfil.ENGENHEIRO)).executar(outra, "percolacao.piping", ENTRADAS));

        when(barragens.buscar(JOAO_LEITE)).thenReturn(Optional.empty());
        assertThrows(BarragemNaoCadastradaException.class,
                () -> executarComo(como(Perfil.ENGENHEIRO)).executar(JOAO_LEITE, "percolacao.piping", ENTRADAS));
        verify(motor, never()).calcular(any());
    }

    @Test
    void catalogoEBuscadoUmaVez() {
        var piping = new DescricaoCalculo("percolacao.piping", "percolacao", "Piping", "AP, Nota 11", List.of(),
                List.of(new DescricaoCalculo.Limite("fs_min_piping", "FS mínimo", 1.5)));
        when(motor.listarCalculos()).thenReturn(List.of(piping));
        var catalogo = new ConsultarCatalogoCalculos(motor, como(Perfil.TECNICO_CAMPO));

        assertEquals(List.of(piping), catalogo.listar());
        assertEquals(Optional.of(piping), catalogo.buscar("percolacao.piping"));
        assertTrue(catalogo.buscar("nao.existe").isEmpty());
        verify(motor, times(1)).listarCalculos();

        assertThrows(AcessoNegadoException.class,
                () -> new ConsultarCatalogoCalculos(motor, AcessoDeTeste.semNinguem()).listar());
    }

    @Test
    void baixarGraficoCopiaAImagem() throws IOException {
        var imagem = Files.writeString(diretorio.resolve("curva.png"), "png");
        var registrado = new CalculoRegistrado(7, JOAO_LEITE, AGORA, "ana", ENTRADAS,
                resultado(List.of(new ResultadoCalculo.Grafico("curva_cota_area_volume", imagem))), "1.0.1");
        when(calculos.buscar(JOAO_LEITE, 7)).thenReturn(Optional.of(registrado));
        var consultar = new ConsultarCalculos(calculos, como(Perfil.TECNICO_CAMPO));

        var destino = consultar.baixarGrafico(JOAO_LEITE, 7, "curva_cota_area_volume", diretorio.resolve("baixado.png"));

        assertEquals("png", Files.readString(destino));
        assertThrows(IllegalArgumentException.class,
                () -> consultar.baixarGrafico(JOAO_LEITE, 7, "outro", diretorio.resolve("x.png")));
        assertThrows(IllegalArgumentException.class,
                () -> consultar.baixarGrafico(JOAO_LEITE, 8, "curva_cota_area_volume", diretorio.resolve("x.png")));
        Files.delete(imagem);
        assertThrows(IllegalStateException.class,
                () -> consultar.baixarGrafico(JOAO_LEITE, 7, "curva_cota_area_volume", diretorio.resolve("x.png")));
    }

    @Test
    void historicoSoDaBarragemDoUsuario() {
        var resumo = new ResumoCalculo(7, "percolacao.piping", "Piping", AGORA, "ana", Severidade.ALERTA, false);
        when(calculos.listar(JOAO_LEITE)).thenReturn(List.of(resumo));
        var consultar = new ConsultarCalculos(calculos, como(Perfil.TECNICO_CAMPO));

        assertEquals(List.of(resumo), consultar.listar(JOAO_LEITE));
        assertThrows(AcessoNegadoException.class, () -> consultar.listar(new BarragemId("serra-mesa")));
        verify(calculos, never()).listar(eq(new BarragemId("serra-mesa")));
        verifyNoInteractions(motor);
    }
}
