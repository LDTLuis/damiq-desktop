package br.com.damiq.desktop.dominio.emergencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentosPaeTest {

    private static final DocumentosPae.Barragem BARRAGEM = new DocumentosPae.Barragem(
            "Barragem do Ribeirão João Leite", "Saneamento de Goiás S.A.", "Goiânia/GO", "Ribeirão João Leite");
    private static final DocumentosPae.Emissor ANA = new DocumentosPae.Emissor(
            "Ana Souza", "Engenheira de segurança de barragens", "CREA-GO 1234/D", "(62) 99999-0001", "ana@x.com");
    private static final ZonedDateTime MOMENTO = ZonedDateTime.parse("2026-12-01T14:32:00-03:00[America/Sao_Paulo]");

    @Test
    void declaracaoDeInicioEmNomeDeQuemEmitiu() {
        var texto = DocumentosPae.declaracaoInicio(BARRAGEM, ANA, NivelEmergencia.AMARELO, MOMENTO,
                "piezômetro PZ-01 acima do limite de alerta");

        assertTrue(texto.startsWith("DECLARAÇÃO DE INÍCIO DE EMERGÊNCIA\nURGENTE"), texto);
        assertTrue(texto.contains("Situação: Nível 2 – amarelo"), texto);
        assertTrue(texto.contains("Empreendedor: Saneamento de Goiás S.A."), texto);
        assertTrue(texto.contains("Eu, Ana Souza, Engenheira de segurança de barragens, CREA-GO 1234/D,"), texto);
        assertTrue(texto.contains("a partir das 14h32 de 01/12/2026, em função da ocorrência de: piezômetro PZ-01"),
                texto);
        assertTrue(texto.contains("Goiânia/GO, 1 de dezembro de 2026."), texto);
        assertTrue(texto.endsWith("FIM DE MENSAGEM"), texto);
    }

    @Test
    void declaracaoDeEncerramentoComObservacao() {
        var texto = DocumentosPae.declaracaoEncerramento(BARRAGEM, ANA, NivelEmergencia.VERMELHO, MOMENTO,
                " Leituras normalizadas após inspeção ");

        assertTrue(texto.contains("Declaração de Encerramento de Emergência, na situação de Nível 3 – vermelho"), texto);
        assertTrue(texto.contains("recuperação das condições adequadas de segurança"), texto);
        assertTrue(texto.contains("Observação: Leituras normalizadas após inspeção\n"), texto);
        assertFalse(DocumentosPae.declaracaoEncerramento(BARRAGEM, ANA, NivelEmergencia.AMARELO, MOMENTO, null)
                .contains("Observação"));
    }

    @Test
    void mensagemDeNotificacaoComDestinatariosEPrazo() {
        var texto = DocumentosPae.mensagemNotificacao(BARRAGEM, ANA, NivelEmergencia.AMARELO, MOMENTO,
                List.of("Saneamento de Goiás S.A.", "SEMAD"), true, "PZ-01 continua subindo", null, 2);

        assertTrue(texto.contains("Município: Goiânia/GO\nRio: Ribeirão João Leite"), texto);
        assertTrue(texto.contains("está ativado o nível de resposta: Nível 2 – amarelo."), texto);
        assertTrue(texto.contains("- Saneamento de Goiás S.A.\n- SEMAD"), texto);
        assertTrue(texto.contains("2) Descrição da situação (causas, evolução)\nPZ-01 continua subindo"), texto);
        assertTrue(texto.contains("colocação em ação das recomendações"), texto);
        assertTrue(texto.contains("Esta é uma mensagem de alteração do nível de segurança, feita por Ana Souza"), texto);
        assertTrue(texto.contains("confirmar seu recebimento a Ana Souza, pelo telefone (62) 99999-0001 e e-mail"),
                texto);
        assertTrue(texto.contains("Nova comunicação será emitida dentro de 2 horas."), texto);
    }

    @Test
    void mensagemSemPrazoESemContatosEmitente() {
        var semContatos = new DocumentosPae.Emissor("Beto", null, null, null, null);

        var texto = DocumentosPae.mensagemNotificacao(BARRAGEM, semContatos, NivelEmergencia.VERDE, MOMENTO, List.of(),
                false, "Surgência a jusante", "Inspeção visual em andamento", null);

        assertTrue(texto.contains("mensagem de declaração do nível de segurança, feita por Beto."), texto);
        assertTrue(texto.contains("confirmar seu recebimento a Beto, pelos contatos do PAE."), texto);
        assertTrue(texto.contains("3) Medidas adotadas\nInspeção visual em andamento"), texto);
        assertTrue(texto.contains("(nenhum contato do PAE cadastrado para este nível)"), texto);
        assertTrue(texto.contains("Nova comunicação será emitida a cada mudança."), texto);
    }

    @Test
    void niveis() {
        assertEquals(NivelEmergencia.AMARELO, NivelEmergencia.de(2));
        assertFalse(NivelEmergencia.VERDE.exigeDeclaracao());
        assertTrue(NivelEmergencia.VERMELHO.exigeDeclaracao());
        assertThrows(IllegalArgumentException.class, () -> NivelEmergencia.de(0));
        assertThrows(IllegalArgumentException.class, () -> NivelEmergencia.de(4));
    }
}
