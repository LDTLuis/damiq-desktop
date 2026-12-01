package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.aplicacao.barragem.BarragemNaoCadastradaException;
import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.configuracao.RepositorioConfiguracoes;
import br.com.damiq.desktop.aplicacao.motor.EntradasInvalidasException;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.motor.MotorCalculo;
import br.com.damiq.desktop.aplicacao.motor.RequisicaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executa um cálculo de engenharia na barragem (RF-04) e o grava (todo cálculo bem-sucedido fica registrado, para
 * auditoria e para os laudos). Os critérios de aceitação vêm da configuração vigente da barragem, publicada pela
 * Central; sem ela, valem os padrões do motor. Os cálculos com gráfico já geram a imagem, para visualizar e baixar.
 *
 * <p>Exige {@link Permissao#EXECUTAR_CALCULOS} na barragem: padrão do engenheiro, ou liberada para o usuário no
 * cadastro da Central.
 */
public final class ExecutarCalculo {

    private static final Logger LOG = LoggerFactory.getLogger(ExecutarCalculo.class);

    private final MotorCalculo motor;
    private final RepositorioBarragens barragens;
    private final RepositorioConfiguracoes configuracoes;
    private final RepositorioCalculos calculos;
    private final ControleAcesso controle;
    private final Path diretorioGraficos;
    private final Clock relogio;
    private volatile String versaoMotor;

    /** @param diretorioGraficos pasta onde ficam as imagens dos cálculos (uma subpasta por cálculo) */
    public ExecutarCalculo(
            MotorCalculo motor,
            RepositorioBarragens barragens,
            RepositorioConfiguracoes configuracoes,
            RepositorioCalculos calculos,
            ControleAcesso controle,
            Path diretorioGraficos,
            Clock relogio) {
        this.motor = Validacao.obrigatorio(motor, "motor de cálculo");
        this.barragens = Validacao.obrigatorio(barragens, "repositório de barragens");
        this.configuracoes = Validacao.obrigatorio(configuracoes, "repositório de configurações");
        this.calculos = Validacao.obrigatorio(calculos, "repositório de cálculos");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
        this.diretorioGraficos = Validacao.obrigatorio(diretorioGraficos, "diretório dos gráficos");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
    }

    /**
     * @param calculo identificador no catálogo (ex.: {@code percolacao.piping})
     * @param entradas valores digitados, pelo nome do campo
     * @return o cálculo gravado, com resultados, memória de cálculo e gráficos
     * @throws AcessoNegadoException se o usuário conectado não puder calcular nessa barragem
     * @throws BarragemNaoCadastradaException se a barragem não existir
     * @throws EntradasInvalidasException se o motor recusar as entradas (um erro por campo); nada é gravado
     * @throws FalhaMotorException se o motor falhar; nada é gravado
     */
    public CalculoRegistrado executar(BarragemId barragem, String calculo, Map<String, ValorEntrada> entradas) {
        var usuario = controle.exigir(Permissao.EXECUTAR_CALCULOS, Validacao.obrigatorio(barragem, "barragem"));
        barragens.buscar(barragem).orElseThrow(() -> new BarragemNaoCadastradaException(barragem));
        var configuracao = configuracoes.vigente(barragem).orElse(null);
        var versao = versaoMotor();

        // pasta própria, para o arquivo de um cálculo nunca ser sobrescrito pelo de outro
        var pasta = diretorioGraficos.resolve(barragem.valor()).resolve(UUID.randomUUID().toString());
        criar(pasta);
        try {
            var resultado = motor.calcular(new RequisicaoCalculo(calculo, entradas, configuracao, pasta));
            if (resultado.graficos().isEmpty()) {
                apagar(pasta);
            }
            var executadoEm = relogio.instant();
            var id = calculos.registrar(barragem, executadoEm, entradas, resultado, versao);
            LOG.info("Cálculo {} ({}) da barragem {} executado por {}: {}",
                    id, resultado.calculo(), barragem, usuario.login(), resultado.status());
            return new CalculoRegistrado(
                    id, barragem, executadoEm, usuario.login().valor(), entradas, resultado, versao);
        } catch (RuntimeException e) {
            apagar(pasta);
            throw e;
        }
    }

    private String versaoMotor() {
        var atual = versaoMotor;
        if (atual == null) {
            atual = motor.info().versaoMotor();
            versaoMotor = atual;
        }
        return atual;
    }

    private static void criar(Path pasta) {
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta dos gráficos " + pasta, e);
        }
    }

    private static void apagar(Path pasta) {
        if (!Files.exists(pasta)) {
            return;
        }
        try (Stream<Path> arquivos = Files.walk(pasta)) {
            arquivos.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException | UncheckedIOException e) {
            LOG.warn("Não foi possível apagar a pasta {}: {}", pasta, e.getMessage());
        }
    }
}
