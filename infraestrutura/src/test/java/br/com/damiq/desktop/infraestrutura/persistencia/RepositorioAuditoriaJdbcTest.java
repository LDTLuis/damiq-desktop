package br.com.damiq.desktop.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.auditoria.AlteracaoCampo;
import br.com.damiq.desktop.aplicacao.auditoria.EventoAcesso;
import br.com.damiq.desktop.aplicacao.auditoria.FiltroAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.OperacaoAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.RegistroAuditoria;
import br.com.damiq.desktop.aplicacao.manutencao.LimparDadosTeste;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.CadastroUsuario;
import br.com.damiq.desktop.dominio.usuario.Login;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.SenhaHash;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import br.com.damiq.desktop.dominio.usuario.VersaoUsuario;
import br.com.damiq.desktop.infraestrutura.LiberadoParaTeste;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Migração V10 (gatilhos de auditoria) e {@link RepositorioAuditoriaJdbc} (RF-12). */
class RepositorioAuditoriaJdbcTest {

    private static final BarragemId REAL = new BarragemId("joao-leite");
    private static final BarragemId DE_TESTE = new BarragemId("uat");
    private static final Login ANA = new Login("ana");
    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-01T11:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T12:00:00Z");
    private static final String HASH = "$2a$10$xLS1W84muMQxPyNj2Sc/QOyVSo8o0GATq/lTMK42I5jWzJQ7Oy.YC";
    private static final String OUTRO_HASH = "$2a$10$zzS1W84muMQxPyNj2Sc/QOyVSo8o0GATq/lTMK42I5jWzJQ7Oy.YC";

    @TempDir
    Path diretorio;

    private DataSource banco;
    private UsuarioId ana;

    @BeforeEach
    void abrir() {
        banco = BancoDados.abrir(diretorio.resolve("damiq.db"));
        var barragens = new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T0));
        barragens.salvar(new Barragem(REAL, "João Leite"));
        barragens.salvar(new Barragem(DE_TESTE, "Barragem de UAT", true));
        var usuarios = new RepositorioUsuariosJdbc(banco, AutoriaDeTeste.em(T0));
        usuarios.salvarCadastro(cadastro(ANA, REAL, "1", "ana@x.com", HASH));
        ana = usuarios.credencial(ANA).orElseThrow().usuario().id();
    }

    private static CadastroUsuario cadastro(Login login, BarragemId barragem, String versao, String email, String hash) {
        return new CadastroUsuario(login, new VersaoUsuario(versao), barragem, Perfil.ENGENHEIRO, "Ana Souza", email,
                null, null, "CREA-GO 1/D", new SenhaHash(hash), false, false);
    }

    private RepositorioAuditoriaJdbc auditoria(Instant momento, UsuarioId usuario) {
        return new RepositorioAuditoriaJdbc(banco, AutoriaDeTeste.em(momento, usuario));
    }

    private RepositorioAuditoriaJdbc auditoria() {
        return auditoria(T2, UsuarioId.SISTEMA);
    }

    private void executar(String sql) throws SQLException {
        try (var conexao = banco.getConnection(); var comando = conexao.createStatement()) {
            comando.executeUpdate(sql);
        }
    }

    @Test
    void alteracaoGuardaAntesEDepoisSoDosCamposQueMudaram() {
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1, ana)).salvar(new Barragem(REAL, "Ribeirão João Leite"));
        // gravar de novo o mesmo valor não é alteração
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T2, ana)).salvar(new Barragem(REAL, "Ribeirão João Leite"));

        var historico = auditoria().historico(REAL, "barragem", "joao-leite");

        assertEquals(1, historico.size());
        var alteracao = historico.getFirst();
        assertEquals(OperacaoAuditoria.ALTERACAO, alteracao.operacao());
        assertEquals(T1, alteracao.momento());
        assertEquals("ana", alteracao.responsavel());
        assertEquals("Ana Souza", alteracao.nomeResponsavel());
        assertEquals(REAL, alteracao.barragem());
        assertEquals(List.of(new AlteracaoCampo("nome", "João Leite", "Ribeirão João Leite")), alteracao.alteracoes());
        assertEquals(false, alteracao.teste());
    }

    @Test
    void exclusaoLogicaERestauracao() {
        new RepositorioUsuariosJdbc(banco, AutoriaDeTeste.em(T1)).excluir(ANA);
        new RepositorioUsuariosJdbc(banco, AutoriaDeTeste.em(T2)).salvarCadastro(cadastro(ANA, REAL, "2", "ana@x.com", HASH));
        var usuario = auditoria().historico(REAL, "usuario", Long.toString(ana.valor()));
        assertEquals(List.of(OperacaoAuditoria.EXCLUSAO, OperacaoAuditoria.RESTAURACAO),
                usuario.stream().map(RegistroAuditoria::operacao).toList());

        var barragens = new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1, ana));
        assertTrue(barragens.excluir(REAL));

        var exclusao = auditoria().historico(REAL, "barragem", "joao-leite").getFirst();

        assertEquals(OperacaoAuditoria.EXCLUSAO, exclusao.operacao());
        assertEquals("ana", exclusao.responsavel());
        assertEquals(List.of(new AlteracaoCampo("excluido_em", null, "2026-12-01T11:00:00.000Z")),
                exclusao.alteracoes());
    }

    @Test
    void senhaNuncaEGravadaECamposDoAcessoNaoGeramAlteracao() throws SQLException {
        var usuarios = new RepositorioUsuariosJdbc(banco, AutoriaDeTeste.em(T1));
        usuarios.registrarAcesso(ana, T1);
        usuarios.registrarFalha(ana, 5);
        usuarios.trocarSenha(ana, new SenhaHash(OUTRO_HASH));
        usuarios.desbloquear(ana);
        assertTrue(auditoria().historico(REAL, "usuario", Long.toString(ana.valor())).isEmpty(),
                "acesso, tentativas, troca de senha e desbloqueio locais vão como eventos de acesso");

        // nova versão publicada pela Central: entra como alteração, com a senha oculta
        new RepositorioUsuariosJdbc(banco, AutoriaDeTeste.em(T2)).salvarCadastro(
                cadastro(ANA, REAL, "2", "ana.souza@x.com", HASH));

        var alteracao = auditoria().historico(REAL, "usuario", Long.toString(ana.valor())).getFirst();
        assertEquals(List.of(
                        new AlteracaoCampo("versao_cadastro", "1", "2"),
                        new AlteracaoCampo("senha_hash", "(oculta)", "(alterada)"),
                        new AlteracaoCampo("email", "ana@x.com", "ana.souza@x.com")),
                alteracao.alteracoes());
        try (var conexao = banco.getConnection();
                var consulta = conexao.createStatement();
                var resultado = consulta.executeQuery("SELECT count(*) FROM auditoria WHERE alteracoes LIKE '%$2a$%'")) {
            resultado.next();
            assertEquals(0, resultado.getInt(1));
        }
    }

    @Test
    void eventosDeAcesso() {
        auditoria(T1, UsuarioId.SISTEMA).registrarAcesso(EventoAcesso.LOGIN_DESCONHECIDO, "  ninguem ", null);
        auditoria(T1, UsuarioId.SISTEMA).registrarAcesso(EventoAcesso.SENHA_INCORRETA, "ana", ana);
        auditoria(T2, ana).registrarAcesso(EventoAcesso.ENTRADA, "ana", ana);
        auditoria(T2, UsuarioId.SISTEMA).registrarAcesso(EventoAcesso.LOGIN_DESCONHECIDO, "x".repeat(500), null);

        var eventos = auditoria().listar(REAL, new FiltroAuditoria(null, null, null, null, OperacaoAuditoria.ACESSO, 10));

        assertEquals(4, eventos.size());
        var entrada = eventos.stream().filter(e -> e.evento() == EventoAcesso.ENTRADA).findFirst().orElseThrow();
        assertEquals("usuario", entrada.tabela());
        assertEquals(Long.toString(ana.valor()), entrada.registro());
        assertEquals(REAL, entrada.barragem());
        assertEquals("ana", entrada.responsavel());
        assertTrue(entrada.alteracoes().isEmpty());
        var desconhecido = eventos.getLast();
        assertEquals(EventoAcesso.LOGIN_DESCONHECIDO, desconhecido.evento());
        assertEquals("ninguem", desconhecido.login());
        assertNull(desconhecido.barragem());
        assertNull(desconhecido.registro());
        assertEquals("sistema", desconhecido.responsavel());
        assertEquals(RepositorioAuditoriaJdbc.TAMANHO_MAXIMO_LOGIN, eventos.getFirst().login().length());
        // a outra barragem vê o login desconhecido (é do aparelho), mas não os eventos da Ana
        assertEquals(List.of(EventoAcesso.LOGIN_DESCONHECIDO, EventoAcesso.LOGIN_DESCONHECIDO),
                auditoria().listar(DE_TESTE, FiltroAuditoria.TUDO).stream().map(RegistroAuditoria::evento).toList());
    }

    @Test
    void filtros() {
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1, ana)).salvar(new Barragem(REAL, "Ribeirão João Leite"));
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T2)).salvar(new Barragem(REAL, "João Leite"));
        auditoria(T2, ana).registrarAcesso(EventoAcesso.ENTRADA, "ana", ana);
        var repositorio = auditoria();

        assertEquals(3, repositorio.listar(REAL, FiltroAuditoria.TUDO).size());
        // das mais recentes para as mais antigas
        assertEquals(T1, repositorio.listar(REAL, FiltroAuditoria.TUDO).getLast().momento());
        assertEquals(2, repositorio.listar(REAL, new FiltroAuditoria(null, null, null, ana, null, 10)).size());
        assertEquals(2, repositorio.listar(REAL, new FiltroAuditoria(null, "barragem", "joao-leite", null, null, 10)).size());
        assertEquals(1, repositorio.listar(REAL, FiltroAuditoria.noPeriodo(new Periodo(T0, T1))).size());
        assertEquals(1, repositorio.listar(REAL, new FiltroAuditoria(null, null, null, null, null, 1)).size());
        assertTrue(repositorio.listar(DE_TESTE, FiltroAuditoria.TUDO).isEmpty());
    }

    @Test
    void auditoriaNaoSeAlteraENaoSeApaga() throws SQLException {
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1, ana)).salvar(new Barragem(REAL, "Ribeirão João Leite"));

        var alterar = assertThrows(SQLException.class, () -> executar("UPDATE auditoria SET tabela = 'x'"));
        var apagar = assertThrows(SQLException.class, () -> executar("DELETE FROM auditoria"));

        assertTrue(alterar.getMessage().contains("não pode ser alterado"), alterar.getMessage());
        assertTrue(apagar.getMessage().contains("não pode ser apagado"), apagar.getMessage());
        assertEquals(1, auditoria().listar(REAL, FiltroAuditoria.TUDO).size());
    }

    @Test
    void limpezaDosDadosDeTesteApagaAAuditoriaDeles() {
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1)).salvar(new Barragem(DE_TESTE, "UAT 2", true));
        new RepositorioBarragensJdbc(banco, AutoriaDeTeste.em(T1)).salvar(new Barragem(REAL, "Ribeirão João Leite"));
        assertTrue(auditoria().listar(DE_TESTE, FiltroAuditoria.TUDO).getFirst().teste());

        var apagados = new LimparDadosTeste(new RepositorioDadosTesteJdbc(banco), LiberadoParaTeste.como("admin", DE_TESTE))
                .executar();

        assertEquals(1, apagados.get("auditoria"));
        assertTrue(auditoria().listar(DE_TESTE, FiltroAuditoria.TUDO).isEmpty());
        assertEquals(1, auditoria().listar(REAL, FiltroAuditoria.TUDO).size());
    }

    @Test
    void exclusaoFisicaDeDadoDeTesteFicaRegistradaComORegistroInteiro() throws SQLException {
        executar("""
                INSERT INTO calculo (barragem_id, calculo, titulo, status, entradas, resultado, versao_motor, executado_em,
                    criado_em, criado_por, atualizado_em, atualizado_por, teste)
                VALUES ('uat', 'borda_livre', 'Borda livre', 'OK', '{}', '{}', '1.0.1', '2026-12-01T10:00:00.000Z',
                    '2026-12-01T10:00:00.000Z', 1, '2026-12-01T10:00:00.000Z', 1, 1)""");
        executar("DELETE FROM calculo");

        var exclusao = auditoria().listar(DE_TESTE, FiltroAuditoria.TUDO).getFirst();

        assertEquals(OperacaoAuditoria.EXCLUSAO_FISICA, exclusao.operacao());
        assertEquals("calculo", exclusao.tabela());
        assertTrue(exclusao.alteracoes().contains(new AlteracaoCampo("calculo", "borda_livre", null)));
        assertTrue(exclusao.teste());
    }
}
