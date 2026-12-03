package br.com.damiq.desktop.inicializacao;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.barragem.ExcluirBarragem;
import br.com.damiq.desktop.aplicacao.barragem.FonteCadastroBarragens;
import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.barragem.SincronizarBarragens;
import br.com.damiq.desktop.aplicacao.auditoria.ConsultarAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.RepositorioAuditoria;
import br.com.damiq.desktop.aplicacao.calculo.ConsultarCalculos;
import br.com.damiq.desktop.aplicacao.calculo.ConsultarCatalogoCalculos;
import br.com.damiq.desktop.aplicacao.calculo.ExecutarCalculo;
import br.com.damiq.desktop.aplicacao.calculo.RepositorioCalculos;
import br.com.damiq.desktop.aplicacao.configuracao.AtualizarConfiguracao;
import br.com.damiq.desktop.aplicacao.configuracao.FonteConfiguracao;
import br.com.damiq.desktop.aplicacao.configuracao.RepositorioConfiguracoes;
import br.com.damiq.desktop.aplicacao.emergencia.ConsultarEmergencias;
import br.com.damiq.desktop.aplicacao.emergencia.GerirEmergencia;
import br.com.damiq.desktop.aplicacao.emergencia.RegistrarAcionamentos;
import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias;
import br.com.damiq.desktop.aplicacao.evento.PublicadorEventos;
import br.com.damiq.desktop.aplicacao.importacao.ImportarMedicoes;
import br.com.damiq.desktop.aplicacao.importacao.LeitorArquivoLeituras;
import br.com.damiq.desktop.aplicacao.manutencao.LimparDadosTeste;
import br.com.damiq.desktop.aplicacao.medicao.ProcessarMedicoes;
import br.com.damiq.desktop.aplicacao.medicao.RepositorioMedicoes;
import br.com.damiq.desktop.aplicacao.medicao.RepositorioProcessamentos;
import br.com.damiq.desktop.aplicacao.monitoramento.ConsultarMonitoramento;
import br.com.damiq.desktop.aplicacao.monitoramento.RepositorioMonitoramento;
import br.com.damiq.desktop.aplicacao.motor.MotorCalculo;
import br.com.damiq.desktop.aplicacao.motor.VerificarCompatibilidadeMotor;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarAcionamento;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarNotificacoes;
import br.com.damiq.desktop.aplicacao.notificacao.NotificarAlertas;
import br.com.damiq.desktop.aplicacao.notificacao.ReconhecerNotificacao;
import br.com.damiq.desktop.aplicacao.notificacao.RepositorioNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.CodificadorSenha;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.aplicacao.usuario.DesbloquearUsuario;
import br.com.damiq.desktop.aplicacao.usuario.Entrar;
import br.com.damiq.desktop.aplicacao.usuario.FonteCadastroUsuarios;
import br.com.damiq.desktop.aplicacao.usuario.RepositorioUsuarios;
import br.com.damiq.desktop.aplicacao.usuario.Sessao;
import br.com.damiq.desktop.aplicacao.usuario.SincronizarUsuarios;
import br.com.damiq.desktop.aplicacao.usuario.TrocarSenha;
import br.com.damiq.desktop.infraestrutura.barragem.FonteCadastroBarragensArquivo;
import br.com.damiq.desktop.infraestrutura.configuracao.FonteConfiguracaoArquivo;
import br.com.damiq.desktop.infraestrutura.importacao.LeitorArquivoLeiturasPadrao;
import br.com.damiq.desktop.infraestrutura.motor.ConfiguracaoMotor;
import br.com.damiq.desktop.infraestrutura.motor.MotorCalculoProcessBuilder;
import br.com.damiq.desktop.infraestrutura.persistencia.Autoria;
import br.com.damiq.desktop.infraestrutura.persistencia.BancoDados;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioBarragensJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioAuditoriaJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioCalculosJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioConfiguracoesJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioDadosTesteJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioEmergenciasJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioMedicoesJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioMonitoramentoJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioNotificacoesJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioProcessamentosJdbc;
import br.com.damiq.desktop.infraestrutura.persistencia.RepositorioUsuariosJdbc;
import br.com.damiq.desktop.infraestrutura.usuario.CodificadorSenhaBcrypt;
import br.com.damiq.desktop.infraestrutura.usuario.FonteCadastroUsuariosArquivo;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import javax.sql.DataSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Configuração do Spring Context: registra os adapters e os casos de uso.
 *
 * <p>Propriedades (via {@code -D}):
 *
 * <ul>
 *   <li>{@code damiq.motor.python}: Python com o motor instalado (padrão: {@code .motor} no diretório de
 *       trabalho);
 *   <li>{@code damiq.motor.tempo-limite-s}: tempo máximo de uma chamada ao motor (padrão: 60);
 *   <li>{@code damiq.dados.diretorio}: dados do usuário (padrão: {@code %APPDATA%\DAMIQ} no Windows,
 *       {@code ~/.local/share/damiq} no Linux);
 *   <li>{@code damiq.banco.arquivo}: banco SQLite (padrão: {@code <dados>/damiq.db});
 *   <li>{@code damiq.cadastro.arquivo}: cadastro das barragens publicado pela Central, até a API existir
 *       (padrão: {@code <dados>/cadastro/barragens.json});
 *   <li>{@code damiq.usuarios.arquivo}: usuários publicados pela Central, até a API existir (padrão:
 *       {@code <dados>/cadastro/usuarios.json});
 *   <li>{@code damiq.acesso.limite-tentativas}: tentativas de acesso malsucedidas seguidas que bloqueiam o
 *       usuário (padrão: 5);
 *   <li>{@code damiq.configuracao.diretorio}: arquivos {@code <id da barragem>.json} com a configuração, até a
 *       Central existir (padrão: {@code <dados>/configuracoes});
 *   <li>{@code damiq.motor.historico-por-instrumento}: leituras anteriores enviadas ao motor por instrumento;
 *       precisa cobrir {@code anomalia.janela_leituras} e {@code sensor_travado.leituras_consecutivas} da
 *       configuração (padrão: 48).
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoAplicacao {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** Eventos da aplicação pelo Spring Events; a interface (JavaFX) os ouve com {@code @EventListener}. */
    @Bean
    PublicadorEventos publicadorEventos(ApplicationEventPublisher publicador) {
        return publicador::publishEvent;
    }

    @Bean
    ConfiguracaoMotor configuracaoMotor(Environment ambiente) {
        var python = ambiente.getProperty("damiq.motor.python");
        var caminho = python != null ? Path.of(python) : ConfiguracaoMotor.pythonDoAmbienteLocal(Path.of(""));
        var tempoLimite = ambiente.getProperty("damiq.motor.tempo-limite-s", Long.class, 60L);
        return ConfiguracaoMotor.python(caminho, Duration.ofSeconds(tempoLimite));
    }

    @Bean
    MotorCalculo motorCalculo(ConfiguracaoMotor configuracaoMotor) {
        return new MotorCalculoProcessBuilder(configuracaoMotor);
    }

    @Bean
    DataSource bancoDados(Environment ambiente) {
        var arquivo = ambiente.getProperty("damiq.banco.arquivo");
        return BancoDados.abrir(arquivo != null ? Path.of(arquivo) : diretorioDados(ambiente).resolve("damiq.db"));
    }

    /** Usuário conectado; é também quem assina as alterações ("sistema" quando ninguém está conectado). */
    @Bean
    Sessao sessao() {
        return new Sessao();
    }

    @Bean
    Autoria autoria(Clock relogio, Sessao sessao) {
        return new Autoria(relogio, sessao);
    }

    @Bean
    ControleAcesso controleAcesso(Sessao sessao) {
        return new ControleAcesso(sessao);
    }

    @Bean
    CodificadorSenha codificadorSenha() {
        return new CodificadorSenhaBcrypt();
    }

    @Bean
    RepositorioUsuarios repositorioUsuarios(DataSource bancoDados, Autoria autoria) {
        return new RepositorioUsuariosJdbc(bancoDados, autoria);
    }

    @Bean
    FonteCadastroUsuarios fonteCadastroUsuarios(Environment ambiente) {
        var arquivo = ambiente.getProperty("damiq.usuarios.arquivo");
        return new FonteCadastroUsuariosArquivo(
                arquivo != null ? Path.of(arquivo) : diretorioDados(ambiente).resolve("cadastro").resolve("usuarios.json"));
    }

    @Bean
    SincronizarUsuarios sincronizarUsuarios(
            FonteCadastroUsuarios fonteCadastroUsuarios,
            RepositorioUsuarios repositorioUsuarios,
            RepositorioBarragens repositorioBarragens) {
        return new SincronizarUsuarios(fonteCadastroUsuarios, repositorioUsuarios, repositorioBarragens);
    }

    @Bean
    Entrar entrar(
            RepositorioUsuarios repositorioUsuarios,
            RepositorioBarragens repositorioBarragens,
            CodificadorSenha codificadorSenha,
            Sessao sessao,
            RepositorioAuditoria repositorioAuditoria,
            Clock relogio,
            Environment ambiente) {
        return new Entrar(repositorioUsuarios, repositorioBarragens, codificadorSenha, sessao, repositorioAuditoria, relogio,
                ambiente.getProperty("damiq.acesso.limite-tentativas", Integer.class, Entrar.LIMITE_TENTATIVAS));
    }

    @Bean
    TrocarSenha trocarSenha(
            RepositorioUsuarios repositorioUsuarios,
            CodificadorSenha codificadorSenha,
            Sessao sessao,
            RepositorioAuditoria repositorioAuditoria) {
        return new TrocarSenha(repositorioUsuarios, codificadorSenha, sessao, repositorioAuditoria);
    }

    @Bean
    DesbloquearUsuario desbloquearUsuario(
            RepositorioUsuarios repositorioUsuarios,
            ControleAcesso controleAcesso,
            RepositorioAuditoria repositorioAuditoria) {
        return new DesbloquearUsuario(repositorioUsuarios, controleAcesso, repositorioAuditoria);
    }

    @Bean
    RepositorioAuditoria repositorioAuditoria(DataSource bancoDados, Autoria autoria) {
        return new RepositorioAuditoriaJdbc(bancoDados, autoria);
    }

    @Bean
    ConsultarAuditoria consultarAuditoria(RepositorioAuditoria repositorioAuditoria, ControleAcesso controleAcesso) {
        return new ConsultarAuditoria(repositorioAuditoria, controleAcesso);
    }

    @Bean
    RepositorioBarragens repositorioBarragens(DataSource bancoDados, Autoria autoria) {
        return new RepositorioBarragensJdbc(bancoDados, autoria);
    }

    @Bean
    RepositorioConfiguracoes repositorioConfiguracoes(DataSource bancoDados, Autoria autoria) {
        return new RepositorioConfiguracoesJdbc(bancoDados, autoria);
    }

    @Bean
    ExcluirBarragem excluirBarragem(RepositorioBarragens repositorioBarragens, ControleAcesso controleAcesso) {
        return new ExcluirBarragem(repositorioBarragens, controleAcesso);
    }

    @Bean
    FonteCadastroBarragens fonteCadastroBarragens(Environment ambiente) {
        var arquivo = ambiente.getProperty("damiq.cadastro.arquivo");
        return new FonteCadastroBarragensArquivo(
                arquivo != null ? Path.of(arquivo) : diretorioDados(ambiente).resolve("cadastro").resolve("barragens.json"));
    }

    @Bean
    SincronizarBarragens sincronizarBarragens(
            FonteCadastroBarragens fonteCadastroBarragens, RepositorioBarragens repositorioBarragens) {
        return new SincronizarBarragens(fonteCadastroBarragens, repositorioBarragens);
    }

    @Bean
    ConsultarBarragens consultarBarragens(RepositorioBarragens repositorioBarragens, ControleAcesso controleAcesso) {
        return new ConsultarBarragens(repositorioBarragens, controleAcesso);
    }

    @Bean
    LimparDadosTeste limparDadosTeste(DataSource bancoDados, ControleAcesso controleAcesso) {
        return new LimparDadosTeste(new RepositorioDadosTesteJdbc(bancoDados), controleAcesso);
    }

    @Bean
    FonteConfiguracao fonteConfiguracao(Environment ambiente) {
        var diretorio = ambiente.getProperty("damiq.configuracao.diretorio");
        return new FonteConfiguracaoArquivo(
                diretorio != null ? Path.of(diretorio) : diretorioDados(ambiente).resolve("configuracoes"));
    }

    @Bean
    VerificarCompatibilidadeMotor verificarCompatibilidadeMotor(MotorCalculo motorCalculo) {
        return new VerificarCompatibilidadeMotor(motorCalculo);
    }

    @Bean
    AtualizarConfiguracao atualizarConfiguracao(
            RepositorioBarragens repositorioBarragens,
            RepositorioConfiguracoes repositorioConfiguracoes,
            FonteConfiguracao fonteConfiguracao,
            MotorCalculo motorCalculo,
            Clock relogio) {
        return new AtualizarConfiguracao(
                repositorioBarragens, repositorioConfiguracoes, fonteConfiguracao, motorCalculo, relogio);
    }

    @Bean
    RepositorioMedicoes repositorioMedicoes(DataSource bancoDados) {
        return new RepositorioMedicoesJdbc(bancoDados);
    }

    @Bean
    RepositorioProcessamentos repositorioProcessamentos(DataSource bancoDados, Autoria autoria) {
        return new RepositorioProcessamentosJdbc(bancoDados, autoria);
    }

    @Bean
    ProcessarMedicoes processarMedicoes(
            RepositorioBarragens repositorioBarragens,
            RepositorioConfiguracoes repositorioConfiguracoes,
            RepositorioMedicoes repositorioMedicoes,
            RepositorioProcessamentos repositorioProcessamentos,
            MotorCalculo motorCalculo,
            PublicadorEventos publicadorEventos,
            Clock relogio,
            ControleAcesso controleAcesso,
            Environment ambiente) {
        return new ProcessarMedicoes(
                repositorioBarragens,
                repositorioConfiguracoes,
                repositorioMedicoes,
                repositorioProcessamentos,
                motorCalculo,
                publicadorEventos,
                relogio,
                controleAcesso,
                ambiente.getProperty("damiq.motor.historico-por-instrumento", Integer.class, 48));
    }

    @Bean
    LeitorArquivoLeituras leitorArquivoLeituras() {
        return new LeitorArquivoLeiturasPadrao();
    }

    @Bean
    ImportarMedicoes importarMedicoes(
            LeitorArquivoLeituras leitorArquivoLeituras,
            ProcessarMedicoes processarMedicoes,
            ControleAcesso controleAcesso) {
        return new ImportarMedicoes(leitorArquivoLeituras, processarMedicoes, controleAcesso);
    }

    @Bean
    RepositorioNotificacoes repositorioNotificacoes(DataSource bancoDados, Autoria autoria) {
        return new RepositorioNotificacoesJdbc(bancoDados, autoria);
    }

    @Bean
    NotificarAlertas notificarAlertas(
            RepositorioNotificacoes repositorioNotificacoes, PublicadorEventos publicadorEventos, Clock relogio) {
        return new NotificarAlertas(repositorioNotificacoes, publicadorEventos, relogio);
    }

    @Bean
    ConsultarNotificacoes consultarNotificacoes(
            RepositorioNotificacoes repositorioNotificacoes, ControleAcesso controleAcesso) {
        return new ConsultarNotificacoes(repositorioNotificacoes, controleAcesso);
    }

    @Bean
    ConsultarAcionamento consultarAcionamento(RepositorioBarragens repositorioBarragens, ControleAcesso controleAcesso) {
        return new ConsultarAcionamento(repositorioBarragens, controleAcesso);
    }

    @Bean
    ReconhecerNotificacao reconhecerNotificacao(
            RepositorioNotificacoes repositorioNotificacoes,
            PublicadorEventos publicadorEventos,
            Clock relogio,
            ControleAcesso controleAcesso) {
        return new ReconhecerNotificacao(repositorioNotificacoes, publicadorEventos, relogio, controleAcesso);
    }

    @Bean
    RepositorioMonitoramento repositorioMonitoramento(DataSource bancoDados) {
        return new RepositorioMonitoramentoJdbc(bancoDados);
    }

    @Bean
    ConsultarMonitoramento consultarMonitoramento(
            RepositorioMonitoramento repositorioMonitoramento,
            RepositorioMedicoes repositorioMedicoes,
            RepositorioNotificacoes repositorioNotificacoes,
            RepositorioEmergencias repositorioEmergencias,
            ControleAcesso controleAcesso) {
        return new ConsultarMonitoramento(repositorioMonitoramento, repositorioMedicoes, repositorioNotificacoes,
                repositorioEmergencias, controleAcesso);
    }

    @Bean
    RepositorioCalculos repositorioCalculos(DataSource bancoDados, Autoria autoria) {
        return new RepositorioCalculosJdbc(bancoDados, autoria);
    }

    @Bean
    ConsultarCatalogoCalculos consultarCatalogoCalculos(MotorCalculo motorCalculo, ControleAcesso controleAcesso) {
        return new ConsultarCatalogoCalculos(motorCalculo, controleAcesso);
    }

    @Bean
    ExecutarCalculo executarCalculo(
            MotorCalculo motorCalculo,
            RepositorioBarragens repositorioBarragens,
            RepositorioConfiguracoes repositorioConfiguracoes,
            RepositorioCalculos repositorioCalculos,
            ControleAcesso controleAcesso,
            Clock relogio,
            Environment ambiente) {
        return new ExecutarCalculo(motorCalculo, repositorioBarragens, repositorioConfiguracoes, repositorioCalculos,
                controleAcesso, diretorioDados(ambiente).resolve("graficos").resolve("calculos"), relogio);
    }

    @Bean
    ConsultarCalculos consultarCalculos(RepositorioCalculos repositorioCalculos, ControleAcesso controleAcesso) {
        return new ConsultarCalculos(repositorioCalculos, controleAcesso);
    }

    /** Fuso das datas e horas escritas nos formulários do PAE ({@code damiq.fuso}, padrão America/Sao_Paulo). */
    @Bean
    ZoneId fusoDocumentos(Environment ambiente) {
        return ZoneId.of(ambiente.getProperty("damiq.fuso", "America/Sao_Paulo"));
    }

    @Bean
    RepositorioEmergencias repositorioEmergencias(DataSource bancoDados, Autoria autoria) {
        return new RepositorioEmergenciasJdbc(bancoDados, autoria);
    }

    @Bean
    ConsultarEmergencias consultarEmergencias(
            RepositorioEmergencias repositorioEmergencias,
            ConsultarAcionamento consultarAcionamento,
            ControleAcesso controleAcesso,
            Clock relogio,
            ZoneId fusoDocumentos) {
        return new ConsultarEmergencias(
                repositorioEmergencias, consultarAcionamento, controleAcesso, relogio, fusoDocumentos);
    }

    @Bean
    GerirEmergencia gerirEmergencia(
            RepositorioEmergencias repositorioEmergencias,
            RepositorioBarragens repositorioBarragens,
            RepositorioNotificacoes repositorioNotificacoes,
            ConsultarAcionamento consultarAcionamento,
            ConsultarEmergencias consultarEmergencias,
            ControleAcesso controleAcesso,
            Clock relogio,
            ZoneId fusoDocumentos) {
        return new GerirEmergencia(repositorioEmergencias, repositorioBarragens, repositorioNotificacoes,
                consultarAcionamento, consultarEmergencias, controleAcesso, relogio, fusoDocumentos);
    }

    @Bean
    RegistrarAcionamentos registrarAcionamentos(
            RepositorioEmergencias repositorioEmergencias,
            RepositorioBarragens repositorioBarragens,
            ControleAcesso controleAcesso,
            Clock relogio) {
        return new RegistrarAcionamentos(repositorioEmergencias, repositorioBarragens, controleAcesso, relogio);
    }

    @Bean
    OuvinteNotificacoes ouvinteNotificacoes(NotificarAlertas notificarAlertas) {
        return new OuvinteNotificacoes(notificarAlertas);
    }

    private static Path diretorioDados(Environment ambiente) {
        var diretorio = ambiente.getProperty("damiq.dados.diretorio");
        return diretorio != null ? Path.of(diretorio) : DiretorioDados.padrao();
    }
}
