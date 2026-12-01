package br.com.damiq.desktop.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.emergencia.DocumentoEmitido;
import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias.NovoDocumento;
import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.ContatoBarragem;
import br.com.damiq.desktop.dominio.barragem.MeioContato;
import br.com.damiq.desktop.dominio.barragem.PapelContato;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Emergências, documentos e acionamentos contra um SQLite temporário. */
class RepositorioEmergenciasJdbcTest {

    private static final BarragemId REAL = new BarragemId("joao-leite");
    private static final BarragemId DE_TESTE = new BarragemId("uat");
    private static final Instant T1 = Instant.parse("2026-12-01T17:32:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T18:32:00Z");
    private static final ContatoBarragem SEMAD = new ContatoBarragem("semad", PapelContato.ENTIDADE_FISCALIZADORA,
            "SEMAD", "Plantão", null, List.of(new MeioContato(MeioContato.Tipo.TELEFONE, "(62) 3201-0000")), 2, null,
            true);

    @TempDir
    Path diretorio;

    private DataSource banco;
    private RepositorioEmergenciasJdbc emergencias;

    @BeforeEach
    void abrir() {
        banco = BancoDados.abrir(diretorio.resolve("damiq.db"));
        var barragens = new RepositorioBarragensJdbc(banco, AutoriaDeTeste.SISTEMA);
        barragens.salvar(new Barragem(REAL, "João Leite"));
        barragens.salvar(new Barragem(DE_TESTE, "Barragem de UAT", true));
        emergencias = new RepositorioEmergenciasJdbc(banco, AutoriaDeTeste.em(T1));
    }

    private static List<NovoDocumento> declaracaoEMensagem(NivelEmergencia nivel) {
        return List.of(new NovoDocumento(TipoDocumento.DECLARACAO_INICIO, nivel, "DECLARAÇÃO..."),
                new NovoDocumento(TipoDocumento.MENSAGEM_NOTIFICACAO, nivel, "MENSAGEM..."));
    }

    @Test
    void cicloCompletoDaEmergencia() {
        var id = emergencias.abrir(REAL, NivelEmergencia.AMARELO, "PZ-01 acima do limite", null, null, T1, T2,
                declaracaoEMensagem(NivelEmergencia.AMARELO));

        var aberta = emergencias.aberta(REAL).orElseThrow();
        assertEquals(id, aberta.id());
        assertEquals(NivelEmergencia.AMARELO, aberta.nivel());
        assertEquals("sistema", aberta.iniciadaPor());
        assertEquals(T2, aberta.proximaComunicacaoEm());
        assertThrows(IllegalStateException.class, () -> emergencias.abrir(REAL, NivelEmergencia.VERDE, "outra", null,
                null, T1, null, List.of()));

        emergencias.alterarNivel(id, NivelEmergencia.VERMELHO, "Carreamento de material", "Rebaixamento do NA", T2,
                null, List.of(new NovoDocumento(TipoDocumento.MENSAGEM_NOTIFICACAO, NivelEmergencia.VERMELHO, "ALT")));
        var vermelha = emergencias.buscar(REAL, id).orElseThrow();
        assertEquals(NivelEmergencia.VERMELHO, vermelha.nivel());
        assertEquals("Rebaixamento do NA", vermelha.medidas());

        emergencias.encerrar(id, T2, "Condições normalizadas",
                List.of(new NovoDocumento(TipoDocumento.DECLARACAO_ENCERRAMENTO, NivelEmergencia.VERMELHO, "FIM")));
        var encerrada = emergencias.buscar(REAL, id).orElseThrow();
        assertFalse(encerrada.aberta());
        assertEquals(T2, encerrada.encerradaEm());
        assertEquals("sistema", encerrada.encerradaPor());
        assertTrue(emergencias.aberta(REAL).isEmpty());
        assertThrows(IllegalStateException.class, () -> emergencias.encerrar(id, T2, null, List.of()));

        assertEquals(List.of(TipoDocumento.DECLARACAO_INICIO, TipoDocumento.MENSAGEM_NOTIFICACAO,
                TipoDocumento.MENSAGEM_NOTIFICACAO, TipoDocumento.DECLARACAO_ENCERRAMENTO),
                emergencias.documentos(id).stream().map(DocumentoEmitido::tipo).toList());
        assertEquals(T1, emergencias.documentos(id).getFirst().emitidoEm());
        assertEquals(List.of(id), emergencias.listar(REAL).stream().map(e -> e.id()).toList());
        assertTrue(emergencias.buscar(DE_TESTE, id).isEmpty());
    }

    @Test
    void acionamentoEConfirmacao() {
        var id = emergencias.abrir(REAL, NivelEmergencia.AMARELO, "PZ-01", null, null, T1, null,
                declaracaoEMensagem(NivelEmergencia.AMARELO));

        var acionamento = emergencias.registrarAcionamento(id, SEMAD, NivelEmergencia.AMARELO, "e-mail", T1, null);

        var registrado = emergencias.buscarAcionamento(REAL, acionamento).orElseThrow();
        assertEquals("semad", registrado.contato());
        assertEquals("SEMAD", registrado.entidade());
        assertEquals("Plantão", registrado.responsavel());
        assertEquals(PapelContato.ENTIDADE_FISCALIZADORA, registrado.papel());
        assertFalse(registrado.confirmado());
        assertTrue(emergencias.buscarAcionamento(DE_TESTE, acionamento).isEmpty());

        assertTrue(emergencias.confirmar(acionamento, T2, "Maria", "por telefone"));
        assertFalse(emergencias.confirmar(acionamento, T2, "Maria", null));
        var confirmado = emergencias.acionamentos(id).getFirst();
        assertEquals(T2, confirmado.confirmadoEm());
        assertEquals("sistema", confirmado.confirmadoPor());
        assertEquals("Maria", confirmado.quemConfirmou());
    }

    @Test
    void emergenciaDeTesteEApagadaNaLimpezaEARealNao() throws SQLException {
        var real = emergencias.abrir(REAL, NivelEmergencia.VERDE, "real", null, null, T1, null,
                List.of(new NovoDocumento(TipoDocumento.MENSAGEM_NOTIFICACAO, NivelEmergencia.VERDE, "M")));
        var deTeste = emergencias.abrir(DE_TESTE, NivelEmergencia.VERDE, "uat", null, null, T1, null,
                List.of(new NovoDocumento(TipoDocumento.MENSAGEM_NOTIFICACAO, NivelEmergencia.VERDE, "M")));
        emergencias.registrarAcionamento(deTeste, SEMAD, NivelEmergencia.VERDE, null, T1, null);

        var apagados = new RepositorioDadosTesteJdbc(banco).apagarDadosDeTeste(DE_TESTE);

        assertEquals(1, apagados.get("emergencia"));
        assertEquals(1, apagados.get("emergencia_documento"));
        assertEquals(1, apagados.get("emergencia_acionamento"));
        assertTrue(emergencias.buscar(DE_TESTE, deTeste).isEmpty());
        assertTrue(emergencias.buscar(REAL, real).isPresent());
        try (var conexao = banco.getConnection(); var comando = conexao.createStatement()) {
            var recusa = assertThrows(SQLException.class, () -> comando.executeUpdate("DELETE FROM emergencia"));
            assertTrue(recusa.getMessage().contains("exclusão lógica"), recusa.getMessage());
        }
    }
}
