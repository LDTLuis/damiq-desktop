package br.com.damiq.desktop.inicializacao;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.importacao.ImportarMedicoes;
import br.com.damiq.desktop.aplicacao.monitoramento.ConsultarMonitoramento;
import br.com.damiq.desktop.aplicacao.usuario.Entrar;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.aplicacao.usuario.TrocarSenha;
import br.com.damiq.desktop.ui.acesso.EntrarControlador;
import br.com.damiq.desktop.ui.acesso.TrocarSenhaControlador;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Mensagens;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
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

    @Bean
    Navegador navegador(ApplicationContext contexto) {
        return new Navegador(contexto::getBean);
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
            Formatos formatos) {
        return new PrincipalControlador(sessao, consultarBarragens, navegador, mensagens, formatos);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    PainelControlador painelControlador(
            ConsultarMonitoramento consultarMonitoramento,
            ImportarMedicoes importarMedicoes,
            Sessao sessao,
            Navegador navegador,
            SegundoPlano segundoPlano,
            Mensagens mensagens,
            Formatos formatos,
            Clock relogio) {
        return new PainelControlador(consultarMonitoramento, importarMedicoes, sessao, navegador, segundoPlano, mensagens,
                formatos, relogio);
    }
}
