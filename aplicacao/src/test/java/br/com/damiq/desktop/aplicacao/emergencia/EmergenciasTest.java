package br.com.damiq.desktop.aplicacao.emergencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarAcionamento;
import br.com.damiq.desktop.aplicacao.notificacao.Notificacao;
import br.com.damiq.desktop.aplicacao.notificacao.RepositorioNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.alerta.CategoriaAlerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.alerta.TipoAlerta;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.CadastroBarragem;
import br.com.damiq.desktop.dominio.barragem.ContatoBarragem;
import br.com.damiq.desktop.dominio.barragem.Coordenadas;
import br.com.damiq.desktop.dominio.barragem.MeioContato;
import br.com.damiq.desktop.dominio.barragem.PapelContato;
import br.com.damiq.desktop.dominio.barragem.UnidadeFederativa;
import br.com.damiq.desktop.dominio.barragem.VersaoCadastro;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.usuario.Login;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link GerirEmergencia}, {@link RegistrarAcionamentos} e {@link ConsultarEmergencias} juntos. */
class EmergenciasTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final BarragemId OUTRA = new BarragemId("serra-mesa");
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final Instant INICIO = Instant.parse("2026-12-01T17:32:00Z");

    private static final ContatoBarragem EQUIPE = contato("equipe", PapelContato.EQUIPE_TECNICA, 1, null);
    private static final ContatoBarragem COORDENADOR = contato("coordenador", PapelContato.COORDENADOR_PAE, 1, null);
    private static final ContatoBarragem EMPREENDEDOR = contato("saneago", PapelContato.EMPREENDEDOR, 1, null);
    private static final ContatoBarragem SEMAD = contato("semad", PapelContato.ENTIDADE_FISCALIZADORA, 2, null);
    private static final ContatoBarragem DEFESA_CIVIL = contato("defesa_civil", PapelContato.DEFESA_CIVIL, 3, null);
    private static final ContatoBarragem SUBSTITUTO = contato("coordenador_2", PapelContato.COORDENADOR_PAE, null,
            "coordenador");

    private static final Usuario ENGENHEIRA = new Usuario(new UsuarioId(7), JOAO_LEITE, new Login("ana"),
            Perfil.ENGENHEIRO, "Ana Souza", "ana@x.com", "(62) 99999-0001", "Engenheira de barragens", "CREA-GO 1/D",
            false, 0, false, null);

    private final AtomicReference<Instant> agora = new AtomicReference<>(INICIO);
    private final Clock relogio = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora.get();
        }
    };

    private final AtomicReference<String> conectado = new AtomicReference<>("ana");
    private final EmergenciasEmMemoria repositorio = new EmergenciasEmMemoria(conectado::get);
    private final RepositorioBarragens barragens = mock(RepositorioBarragens.class);
    private final RepositorioNotificacoes notificacoes = mock(RepositorioNotificacoes.class);

    private static ContatoBarragem contato(String chave, PapelContato papel, Integer nivel, String substitui) {
        return new ContatoBarragem(chave, papel, "Entidade " + chave, "Resp. " + chave, null,
                List.of(new MeioContato(MeioContato.Tipo.TELEFONE, "199")), nivel, substitui, false);
    }

    @BeforeEach
    void cadastro() {
        when(barragens.buscarCadastro(JOAO_LEITE)).thenReturn(Optional.of(new CadastroBarragem(JOAO_LEITE,
                new VersaoCadastro("1"), "Barragem do Ribeirão João Leite", false, "Saneago", "Abastecimento",
                List.of("Goiânia"), UnidadeFederativa.GO, new Coordenadas(-16.57, -49.21), "Ribeirão João Leite",
                "CCR", 50, 129_000_000, List.of(), List.of(),
                List.of(EQUIPE, COORDENADOR, SUBSTITUTO, EMPREENDEDOR, SEMAD, DEFESA_CIVIL))));
    }

    private ConsultarEmergencias consultarComo(ControleAcesso controle) {
        return new ConsultarEmergencias(repositorio, new ConsultarAcionamento(barragens, controle), controle, relogio,
                BRASILIA);
    }

    private GerirEmergencia gerirComo(ControleAcesso controle) {
        var acionamento = new ConsultarAcionamento(barragens, controle);
        return new GerirEmergencia(repositorio, barragens, notificacoes, acionamento, consultarComo(controle),
                controle, relogio, BRASILIA);
    }

    private RegistrarAcionamentos registrarComo(ControleAcesso controle) {
        return new RegistrarAcionamentos(repositorio, barragens, controle, relogio);
    }

    private final ControleAcesso ana = AcessoDeTeste.conectado(ENGENHEIRA);
    private final ControleAcesso tecnico = AcessoDeTeste.conectado("tecnico", JOAO_LEITE, Perfil.TECNICO_CAMPO);

    private static List<TipoDocumento> tipos(EmergenciaCompleta e) {
        return e.documentos().stream().map(DocumentoEmitido::tipo).toList();
    }

    @Test
    void declararAmareloEmiteDeclaracaoEMensagemEmNomeDeQuemEmitiu() {
        var e = gerirComo(ana).declarar(JOAO_LEITE, 2, "PZ-01 acima do limite de alerta", null, null, 2);

        assertEquals(NivelEmergencia.AMARELO, e.emergencia().nivel());
        assertEquals("ana", e.emergencia().iniciadaPor());
        assertEquals(INICIO.plus(Duration.ofHours(2)), e.emergencia().proximaComunicacaoEm());
        assertEquals(List.of(TipoDocumento.DECLARACAO_INICIO, TipoDocumento.MENSAGEM_NOTIFICACAO), tipos(e));
        var declaracao = e.documentos().getFirst().texto();
        assertTrue(declaracao.contains("Eu, Ana Souza, Engenheira de barragens, CREA-GO 1/D,"), declaracao);
        assertTrue(declaracao.contains("a partir das 14h32 de 01/12/2026"), declaracao);
        var mensagem = e.documentos().getLast().texto();
        assertTrue(mensagem.contains("- Entidade saneago (Resp. saneago)\n- Entidade semad (Resp. semad)"), mensagem);
        assertFalse(mensagem.contains("defesa_civil"), mensagem);
        assertTrue(mensagem.contains("Nova comunicação será emitida dentro de 2 horas."), mensagem);
    }

    @Test
    void verdeSoComMensagemEEncerramentoSemDeclaracao() {
        var gerir = gerirComo(ana);
        var verde = gerir.declarar(JOAO_LEITE, 1, "Surgência a jusante", "Inspeção visual", null, null);

        assertEquals(List.of(TipoDocumento.MENSAGEM_NOTIFICACAO), tipos(verde));

        var encerrada = gerir.encerrar(JOAO_LEITE, "Surgência estancada");

        assertEquals(List.of(TipoDocumento.MENSAGEM_NOTIFICACAO), tipos(encerrada));
        assertFalse(encerrada.emergencia().aberta());
        assertEquals("Surgência estancada", encerrada.emergencia().observacaoEncerramento());
        assertNull(encerrada.aAcionar());
        assertTrue(encerrada.pendencias().isEmpty());
    }

    @Test
    void doVerdeAoVermelhoEEncerramento() {
        var gerir = gerirComo(ana);
        gerir.declarar(JOAO_LEITE, 1, "Surgência a jusante", null, null, null);
        agora.set(INICIO.plusSeconds(3600));

        var vermelho = gerir.alterarNivel(JOAO_LEITE, 3, "Surgência com carreamento de material", null, 1);

        assertEquals(NivelEmergencia.VERMELHO, vermelho.emergencia().nivel());
        assertEquals(List.of(TipoDocumento.MENSAGEM_NOTIFICACAO, TipoDocumento.DECLARACAO_INICIO,
                TipoDocumento.MENSAGEM_NOTIFICACAO), tipos(vermelho));
        assertTrue(vermelho.documentos().getLast().texto().contains("mensagem de alteração"));
        assertThrows(IllegalArgumentException.class, () -> gerir.alterarNivel(JOAO_LEITE, 3, "x", null, null));

        var amarelo = gerir.alterarNivel(JOAO_LEITE, 2, "Carreamento contido", null, null);
        // a declaração de início já foi emitida: só a mensagem de alteração
        assertEquals(4, amarelo.documentos().size());

        var encerrada = gerir.encerrar(JOAO_LEITE, null);
        assertEquals(TipoDocumento.DECLARACAO_ENCERRAMENTO, encerrada.documentos().getLast().tipo());
        assertEquals(NivelEmergencia.AMARELO, encerrada.documentos().getLast().nivel());
        assertThrows(IllegalStateException.class, () -> gerir.encerrar(JOAO_LEITE, null));
    }

    @Test
    void umaEmergenciaAbertaPorBarragem() {
        var gerir = gerirComo(ana);
        gerir.declarar(JOAO_LEITE, 2, "PZ-01 acima do limite", null, null, null);

        assertThrows(IllegalStateException.class, () -> gerir.declarar(JOAO_LEITE, 3, "outra", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> gerir.declarar(JOAO_LEITE, 4, "x", null, null, null));
        gerir.encerrar(JOAO_LEITE, null);
        assertThrows(IllegalStateException.class, () -> gerir.alterarNivel(JOAO_LEITE, 2, "x", null, null));
        gerir.declarar(JOAO_LEITE, 1, "Nova ocorrência", null, null, null);
        assertEquals(2, consultarComo(ana).listar(JOAO_LEITE).size());
    }

    @Test
    void notificacaoDeOrigemTemDeSerDaBarragem() {
        var daOutra = new Notificacao(9L, OUTRA, new CodigoInstrumento("PZ-01"), TipoAlerta.LIMITE,
                CategoriaAlerta.SEGURANCA, Severidade.ALERTA, "m", false, 2, 1, INICIO, INICIO, null);
        when(notificacoes.buscar(9)).thenReturn(Optional.of(daOutra));

        assertThrows(IllegalArgumentException.class,
                () -> gerirComo(ana).declarar(JOAO_LEITE, 2, "x", null, 9L, null));
        assertThrows(IllegalArgumentException.class,
                () -> gerirComo(ana).declarar(JOAO_LEITE, 2, "x", null, 10L, null));
    }

    @Test
    void acionamentosConfirmacoesEPendencias() {
        gerirComo(ana).declarar(JOAO_LEITE, 2, "PZ-01 acima do limite", null, null, 1);
        var consultar = consultarComo(tecnico);

        var inicio = consultar.aberta(JOAO_LEITE).orElseThrow();
        assertEquals(List.of("Acionar Entidade equipe (equipe tecnica)", "Acionar Entidade coordenador (coordenador pae)",
                "Acionar Entidade saneago (empreendedor)", "Acionar Entidade semad (entidade fiscalizadora)"),
                inicio.pendencias());

        // o técnico em campo faz as ligações; o substituto vale pelo titular
        conectado.set("tecnico");
        var registrar = registrarComo(tecnico);
        var equipe = registrar.acionar(JOAO_LEITE, "equipe", "telefone 199", null);
        registrar.acionar(JOAO_LEITE, "coordenador_2", null, "titular não atendeu");
        registrar.acionar(JOAO_LEITE, "saneago", "e-mail", null);
        registrar.acionar(JOAO_LEITE, "semad", "e-mail", null);
        var confirmado = registrar.confirmarRecebimento(JOAO_LEITE, equipe.id(), "João (plantão)", null);

        assertEquals("tecnico", equipe.acionadoPor());
        assertEquals(NivelEmergencia.AMARELO, equipe.nivel());
        assertTrue(confirmado.confirmado());
        assertEquals("João (plantão)", confirmado.quemConfirmou());
        assertThrows(IllegalStateException.class,
                () -> registrar.confirmarRecebimento(JOAO_LEITE, equipe.id(), null, null));
        assertThrows(IllegalArgumentException.class, () -> registrar.acionar(JOAO_LEITE, "nao_existe", null, null));

        agora.set(INICIO.plus(Duration.ofMinutes(61)));
        var depois = consultar.aberta(JOAO_LEITE).orElseThrow();
        assertEquals(List.of("Aguardando a confirmação de recebimento de Entidade coordenador_2",
                "Aguardando a confirmação de recebimento de Entidade saneago",
                "Aguardando a confirmação de recebimento de Entidade semad",
                "Nova comunicação atrasada: estava prevista para 01/12/2026 às 15h32"), depois.pendencias());
        assertEquals(4, depois.acionamentos().size());
    }

    @Test
    void acionarSoComEmergenciaAberta() {
        assertThrows(IllegalStateException.class,
                () -> registrarComo(tecnico).acionar(JOAO_LEITE, "equipe", null, null));
    }

    @Test
    void permissoes() {
        assertThrows(AcessoNegadoException.class,
                () -> gerirComo(tecnico).declarar(JOAO_LEITE, 2, "x", null, null, null));
        var semGestao = AcessoDeTeste.conectado(AcessoDeTeste.usuario("eng", JOAO_LEITE, Perfil.ENGENHEIRO,
                PermissoesIndividuais.retirando(Permissao.GERIR_EMERGENCIA)));
        assertThrows(AcessoNegadoException.class,
                () -> gerirComo(semGestao).declarar(JOAO_LEITE, 2, "x", null, null, null));
        var daOutra = AcessoDeTeste.conectado("eng", OUTRA, Perfil.ENGENHEIRO);
        assertThrows(AcessoNegadoException.class,
                () -> gerirComo(daOutra).declarar(JOAO_LEITE, 2, "x", null, null, null));

        var admin = AcessoDeTeste.conectado("admin", JOAO_LEITE, Perfil.ADMINISTRADOR);
        gerirComo(admin).declarar(JOAO_LEITE, 1, "Declarada pelo administrador", null, null, null);
        var tecnicoSemAcionar = AcessoDeTeste.conectado(AcessoDeTeste.usuario("tec", JOAO_LEITE, Perfil.TECNICO_CAMPO,
                PermissoesIndividuais.retirando(Permissao.REGISTRAR_ACIONAMENTOS)));
        assertThrows(AcessoNegadoException.class,
                () -> registrarComo(tecnicoSemAcionar).acionar(JOAO_LEITE, "equipe", null, null));
        assertThrows(AcessoNegadoException.class, () -> consultarComo(daOutra).aberta(JOAO_LEITE));
    }
}
