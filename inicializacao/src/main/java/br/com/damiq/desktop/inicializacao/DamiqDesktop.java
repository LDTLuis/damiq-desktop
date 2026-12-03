package br.com.damiq.desktop.inicializacao;

import br.com.damiq.desktop.aplicacao.barragem.FalhaFonteCadastroException;
import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.barragem.SincronizarBarragens;
import br.com.damiq.desktop.aplicacao.configuracao.AtualizarConfiguracao;
import br.com.damiq.desktop.aplicacao.configuracao.FalhaFonteConfiguracaoException;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.motor.VerificarCompatibilidadeMotor;
import br.com.damiq.desktop.aplicacao.notificacao.NotificarAlertas;
import br.com.damiq.desktop.aplicacao.usuario.FalhaFonteUsuariosException;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.aplicacao.usuario.SincronizarUsuarios;
import br.com.damiq.desktop.ui.comum.AplicativoDamiq;
import br.com.damiq.desktop.ui.comum.EstadoAplicativo;
import br.com.damiq.desktop.ui.comum.Navegador;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Ponto de entrada do Desktop DAMIQ: sobe o Spring Context com a montagem dos módulos, prepara o back (banco,
 * cadastros, configurações, motor, notificações pendentes) e só então abre a janela JavaFX. Retorna quando a
 * janela fecha.
 */
public final class DamiqDesktop {

    private static final Logger LOG = LoggerFactory.getLogger(DamiqDesktop.class);

    private DamiqDesktop() {}

    public static void main(String[] args) {
        try (var contexto = new AnnotationConfigApplicationContext(ConfiguracaoAplicacao.class, ConfiguracaoInterface.class)) {
            LOG.info("DAMIQ Desktop iniciado ({} beans)", contexto.getBeanDefinitionCount());
            prepararBack(contexto);
            var sessao = contexto.getBean(Sessao.class);
            AplicativoDamiq.abrir(contexto.getBean(Navegador.class), sessao::encerrar);
            LOG.info("Janela fechada; encerrando o DAMIQ Desktop");
        }
    }

    /** Passos de inicialização do back, na ordem; cada falha é registrada e o aplicativo segue com a cópia local. */
    static void prepararBack(ApplicationContext contexto) {
        try {
            contexto.getBean(SincronizarBarragens.class).executar();
        } catch (FalhaFonteCadastroException e) {
            LOG.warn("Cadastro de barragens não sincronizado; usando a cópia local: {}", e.getMessage());
        }
        // depois das barragens: cada usuário pertence a uma
        try {
            contexto.getBean(SincronizarUsuarios.class).executar();
        } catch (FalhaFonteUsuariosException e) {
            LOG.warn("Cadastro de usuários não sincronizado; usando a cópia local: {}", e.getMessage());
        }
        boolean motorDisponivel = true;
        var estado = contexto.getBeanProvider(EstadoAplicativo.class);
        try {
            var info = contexto.getBean(VerificarCompatibilidadeMotor.class).executar();
            estado.ifAvailable(e -> e.motorDisponivel(info.versaoMotor()));
        } catch (FalhaMotorException e) {
            motorDisponivel = false;
            estado.ifAvailable(EstadoAplicativo::motorIndisponivel);
            LOG.error("Motor de cálculo indisponível: {}", e.getMessage());
        }
        // a configuração publicada é validada no motor antes de valer: sem motor, fica a vigente
        if (motorDisponivel) {
            atualizarConfiguracoes(contexto);
        }
        // alertas gravados sem notificação (ex.: o app fechou logo depois de um processamento)
        var recuperadas = contexto.getBean(NotificarAlertas.class).executarPendentes();
        if (!recuperadas.isEmpty()) {
            LOG.warn("{} notificações geradas para alertas pendentes", recuperadas.size());
        }
    }

    /** Configuração de monitoramento de cada barragem do aparelho (sem ela, a importação é recusada). */
    private static void atualizarConfiguracoes(ApplicationContext contexto) {
        var atualizar = contexto.getBean(AtualizarConfiguracao.class);
        for (var barragem : contexto.getBean(RepositorioBarragens.class).listar()) {
            try {
                var resultado = atualizar.executar(barragem.id());
                LOG.info("Configuração da barragem {}: {} ({})", barragem.id(), resultado.situacao(), resultado.versao());
            } catch (FalhaFonteConfiguracaoException e) {
                LOG.warn("Configuração da barragem {} não atualizada; mantida a vigente: {}", barragem.id(), e.getMessage());
            } catch (FalhaMotorException e) {
                LOG.error("Configuração da barragem {} não validada pelo motor: {}", barragem.id(), e.getMessage());
            }
        }
    }
}
