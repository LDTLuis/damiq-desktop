package br.com.damiq.desktop.inicializacao;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.calculo.ConsultarCalculos;
import br.com.damiq.desktop.aplicacao.importacao.ImportarMedicoes;
import br.com.damiq.desktop.aplicacao.monitoramento.ConsultarMonitoramento;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.Entrar;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.aplicacao.usuario.TrocarSenha;
import br.com.damiq.desktop.ui.acesso.EntrarControlador;
import br.com.damiq.desktop.ui.acesso.TrocarSenhaControlador;
import br.com.damiq.desktop.ui.comum.EstadoAplicativo;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.PreferenciasInterface;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import br.com.damiq.desktop.ui.comum.SituacaoAtual;
import br.com.damiq.desktop.ui.configuracao.ConfiguracoesControlador;
import br.com.damiq.desktop.ui.painel.PainelControlador;
import br.com.damiq.desktop.ui.principal.PrincipalControlador;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * Montagem da interface JavaFX: peças comuns do {@code ui} e os controladores das telas, criados de novo a cada
 * vez que a tela abre (escopo protótipo). O {@link Navegador} recebe {@code contexto::getBean} como fábrica, então o
 * {@code ui} não conhece o Spring.
 */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoInterface {

    @Bean
    Formatos formatos(ZoneId fusoDocumentos) {
        return new Formatos(fusoDocumentos);
    }

    @Bean
    Mensagens mensagens(Formatos formatos) {
        return new Mensagens(formatos);
    }

    @Bean(destroyMethod = "encerrar")
    SegundoPlano segundoPlano() {
        return new SegundoPlano();
    }

    /** Tema e outras preferências da interface, guardados no aparelho. */
    @Bean
    PreferenciasInterface preferenciasInterface() {
        return PreferenciasInterface.doAparelho();
    }

    @Bean
    Navegador navegador(ApplicationContext contexto, PreferenciasInterface preferenciasInterface) {
        return new Navegador(contexto::getBean, preferenciasInterface);
    }

    /** Nível do PAE e contador de notificações, compartilhados entre a Visão geral e a janela principal. */
    @Bean
    SituacaoAtual situacaoAtual() {
        return new SituacaoAtual();
    }

    /** Versão do motor para a barra de status; preenchida por {@link DamiqDesktop#prepararBack}. */
    @Bean
    EstadoAplicativo estadoAplicativo() {
        return new EstadoAplicativo();
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    EntrarControlador entrarControlador(
            Entrar entrar, Navegador navegador, SegundoPlano segundoPlano, Mensagens mensagens) {
        return new EntrarControlador(entrar, navegador, segundoPlano, mensagens);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    TrocarSenhaControlador trocarSenhaControlador(
            TrocarSenha trocarSenha, Sessao sessao, Navegador navegador, SegundoPlano segundoPlano, Mensagens mensagens) {
        return new TrocarSenhaControlador(trocarSenha, sessao, navegador, segundoPlano, mensagens);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    PrincipalControlador principalControlador(
            Sessao sessao,
            ConsultarBarragens consultarBarragens,
            Navegador navegador,
            Mensagens mensagens,
            Formatos formatos,
            SituacaoAtual situacaoAtual,
            EstadoAplicativo estadoAplicativo,
            PreferenciasInterface preferenciasInterface) {
        return new PrincipalControlador(sessao, consultarBarragens, navegador, mensagens, formatos, situacaoAtual,
                estadoAplicativo, preferenciasInterface);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    PainelControlador painelControlador(
            ConsultarMonitoramento consultarMonitoramento,
            ConsultarNotificacoes consultarNotificacoes,
            ConsultarCalculos consultarCalculos,
            ImportarMedicoes importarMedicoes,
            Sessao sessao,
            Navegador navegador,
            SegundoPlano segundoPlano,
            Mensagens mensagens,
            Formatos formatos,
            SituacaoAtual situacaoAtual,
            Clock relogio) {
        return new PainelControlador(consultarMonitoramento, consultarNotificacoes, consultarCalculos, importarMedicoes,
                sessao, navegador, segundoPlano, mensagens, formatos, situacaoAtual, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    ConfiguracoesControlador configuracoesControlador(Navegador navegador) {
        return new ConfiguracoesControlador(navegador);
    }
}
