package br.com.damiq.desktop.aplicacao.auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Consulta da auditoria (RF-12): só com {@link Permissao#CONSULTAR_AUDITORIA} e na barragem do usuário. */
class ConsultarAuditoriaTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final Instant AGORA = Instant.parse("2026-12-02T13:00:00Z");
    private static final RegistroAuditoria ALTERACAO = new RegistroAuditoria(7, AGORA, JOAO_LEITE, "notificacao", "3",
            OperacaoAuditoria.ALTERACAO, null, List.of(new AlteracaoCampo("severidade", "ALERTA", "EMERGENCIA")),
            null, "sistema", "sistema", false);

    private final RepositorioAuditoria repositorio = mock(RepositorioAuditoria.class);

    private ConsultarAuditoria como(ControleAcesso controle) {
        return new ConsultarAuditoria(repositorio, controle);
    }

    @Test
    void administradorConsultaAAuditoriaDaBarragem() {
        when(repositorio.listar(JOAO_LEITE, FiltroAuditoria.TUDO)).thenReturn(List.of(ALTERACAO));
        when(repositorio.historico(JOAO_LEITE, "notificacao", "3")).thenReturn(List.of(ALTERACAO));
        var consultar = como(AcessoDeTeste.conectado("admin", JOAO_LEITE, Perfil.ADMINISTRADOR));

        assertEquals(List.of(ALTERACAO), consultar.listar(JOAO_LEITE, FiltroAuditoria.TUDO));
        assertEquals(List.of(ALTERACAO), consultar.historico(JOAO_LEITE, "notificacao", "3"));
    }

    @Test
    void engenheiroSoComAPermissaoLiberadaNaCentral() {
        var semPermissao = como(AcessoDeTeste.conectado("eng", JOAO_LEITE, Perfil.ENGENHEIRO));
        assertThrows(AcessoNegadoException.class, () -> semPermissao.listar(JOAO_LEITE, FiltroAuditoria.TUDO));

        var liberado = como(AcessoDeTeste.conectado(AcessoDeTeste.usuario("eng", JOAO_LEITE, Perfil.ENGENHEIRO,
                PermissoesIndividuais.liberando(Permissao.CONSULTAR_AUDITORIA))));
        when(repositorio.listar(JOAO_LEITE, FiltroAuditoria.TUDO)).thenReturn(List.of(ALTERACAO));
        assertEquals(List.of(ALTERACAO), liberado.listar(JOAO_LEITE, FiltroAuditoria.TUDO));
    }

    @Test
    void recusaTecnicoAdministradorSemAPermissaoEOutraBarragem() {
        var tecnico = como(AcessoDeTeste.conectado("tecnico", JOAO_LEITE, Perfil.TECNICO_CAMPO));
        var retirada = como(AcessoDeTeste.conectado(AcessoDeTeste.usuario("admin", JOAO_LEITE, Perfil.ADMINISTRADOR,
                PermissoesIndividuais.retirando(Permissao.CONSULTAR_AUDITORIA))));
        var outra = como(AcessoDeTeste.conectado("admin", new BarragemId("serra-mesa"), Perfil.ADMINISTRADOR));

        assertThrows(AcessoNegadoException.class, () -> tecnico.listar(JOAO_LEITE, FiltroAuditoria.TUDO));
        assertThrows(AcessoNegadoException.class, () -> retirada.historico(JOAO_LEITE, "notificacao", "3"));
        assertThrows(AcessoNegadoException.class, () -> outra.listar(JOAO_LEITE, FiltroAuditoria.TUDO));
        assertThrows(AcessoNegadoException.class,
                () -> como(AcessoDeTeste.semNinguem()).listar(JOAO_LEITE, FiltroAuditoria.TUDO));
        verifyNoInteractions(repositorio);
    }

    @Test
    void filtroValidaOLimite() {
        var periodo = new Periodo(AGORA.minusSeconds(3600), AGORA);
        assertEquals(FiltroAuditoria.LIMITE_PADRAO, FiltroAuditoria.noPeriodo(periodo).limite());
        assertEquals(null, new FiltroAuditoria(null, " ", "", null, null, 10).tabela());
        assertThrows(IllegalArgumentException.class, () -> new FiltroAuditoria(null, null, null, null, null, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new FiltroAuditoria(null, null, null, null, null, FiltroAuditoria.LIMITE_MAXIMO + 1));
        assertThrows(IllegalArgumentException.class, () -> new RegistroAuditoria(1, AGORA, null, "usuario", null,
                OperacaoAuditoria.ACESSO, null, null, "x", "sistema", "sistema", false));
    }
}
