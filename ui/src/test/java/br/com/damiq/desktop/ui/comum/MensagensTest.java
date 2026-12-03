package br.com.damiq.desktop.ui.comum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.barragem.BarragemNaoCadastradaException;
import br.com.damiq.desktop.aplicacao.configuracao.ConfiguracaoAusenteException;
import br.com.damiq.desktop.aplicacao.importacao.ArquivoLeiturasInvalidoException;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.ui.Exemplos;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Test;

class MensagensTest {

    private final Mensagens mensagens = new Mensagens(new Formatos());
    private final Optional<Usuario> tecnico = Optional.of(Exemplos.usuario(Perfil.TECNICO_CAMPO));

    @Test
    void entradaRecusadaUsaOTextoDoBack() {
        var mensagem = mensagens.de(new EntradaRecusadaException(
                EntradaRecusadaException.Motivo.BLOQUEADO, "Usuário bloqueado; procure o administrador"), Optional.empty());

        assertEquals(new Mensagem(Mensagem.Tipo.AVISO, "Usuário bloqueado; procure o administrador", false), mensagem);
    }

    @Test
    void permissaoNegadaComOPerfilDoCatalogo() {
        // MSG-12: o texto técnico do back ("O perfil TECNICO_CAMPO de ... não permite ...") não vai para a tela
        var mensagem = mensagens.de(
                new AcessoNegadoException("O perfil TECNICO_CAMPO de tecnico.campo.demo não permite EXECUTAR_CALCULOS"), tecnico);

        assertEquals("Seu perfil (Técnico de campo) não permite esta operação", mensagem.texto());
        assertFalse(mensagem.voltarParaEntrar());
    }

    @Test
    void outraBarragem() {
        var mensagem = mensagens.de(
                new AcessoNegadoException("O usuário tecnico.demo não tem acesso à barragem outra"), tecnico);

        assertEquals(Mensagens.OUTRA_BARRAGEM, mensagem.texto());
    }

    @Test
    void semUsuarioConectadoVoltaParaEntrar() {
        var mensagem = mensagens.de(new AcessoNegadoException("Nenhum usuário conectado"), Optional.empty());

        assertTrue(mensagem.voltarParaEntrar());
    }

    @Test
    void trocaDeSenhaPendente() {
        assertEquals("Troque a senha antes de continuar",
                mensagens.de(new AcessoNegadoException("Troque a senha antes de continuar"), tecnico).texto());
    }

    @Test
    void politicaDeSenhaComInicialMaiuscula() {
        // MSG-07: o back escreve em minúsculas
        assertEquals("A senha deve ter pelo menos 10 caracteres",
                mensagens.de(new IllegalArgumentException("a senha deve ter pelo menos 10 caracteres"), tecnico).texto());
    }

    @Test
    void importacao() {
        assertEquals("O arquivo x.csv não tem leituras",
                mensagens.de(new ArquivoLeiturasInvalidoException("O arquivo x.csv não tem leituras"), tecnico).texto());
        assertEquals(Mensagens.SEM_CONFIGURACAO,
                mensagens.de(new ConfiguracaoAusenteException(Exemplos.BARRAGEM), tecnico).texto());
        assertEquals(Mensagem.Tipo.AVISO,
                mensagens.de(new BarragemNaoCadastradaException(Exemplos.BARRAGEM), tecnico).tipo());
    }

    @Test
    void falhasDoMotor() {
        var tempo = mensagens.de(new FalhaMotorException("O motor de cálculo não respondeu em 60 s"), tecnico);
        assertEquals("O processamento excedeu o tempo limite de 60 s; nada foi gravado", tempo.texto());
        assertEquals(Mensagem.Tipo.ERRO, tempo.tipo());

        assertEquals(Mensagens.FALHA_PROCESSAMENTO,
                mensagens.de(new FalhaMotorException("Erro interno do motor na operação processar_lote"), tecnico).texto());
    }

    @Test
    void falhaInesperadaNaoMostraDetalheTecnico() {
        var mensagem = mensagens.de(new ExecutionException(new IllegalStateException("SQLITE_BUSY")), tecnico);

        assertEquals(new Mensagem(Mensagem.Tipo.ERRO, Mensagens.GENERICA, false), mensagem);
    }

    @Test
    void desembrulhaAExcecaoDaExecucaoEmSegundoPlano() {
        var mensagem = mensagens.de(new ExecutionException(new ConfiguracaoAusenteException(Exemplos.BARRAGEM)), tecnico);

        assertEquals(Mensagens.SEM_CONFIGURACAO, mensagem.texto());
    }
}
