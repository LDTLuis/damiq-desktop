package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.aplicacao.barragem.BarragemNaoCadastradaException;
import br.com.damiq.desktop.aplicacao.configuracao.ConfiguracaoAusenteException;
import br.com.damiq.desktop.aplicacao.importacao.ArquivoLeiturasInvalidoException;
import br.com.damiq.desktop.aplicacao.motor.EntradasInvalidasException;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.motor.RequisicaoRecusadaException;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.EntradaRecusadaException;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;

/**
 * Converte as exceções da aplicação nas mensagens do catálogo (seção 2.4 da documentação acadêmica; tabela "Erros
 * e mensagens" do Guia do front). O usuário nunca vê pilha de erro nem texto técnico: quando o back ainda usa um
 * texto técnico (perfil e barragem nas recusas de acesso, falhas do motor), o texto do catálogo é montado aqui.
 */
public final class Mensagens {

    /** Falha inesperada (banco, disco, defeito). */
    public static final String GENERICA = "Não foi possível concluir; tente de novo";
    /** MSG-21. */
    public static final String SEM_CONFIGURACAO =
            "A barragem ainda não tem configuração de monitoramento; importação cancelada";
    /** MSG-22. */
    public static final String FALHA_PROCESSAMENTO =
            "Não foi possível processar as leituras; nada foi gravado. Tente novamente ou procure o suporte";
    /** MSG-13. */
    public static final String OUTRA_BARRAGEM = "Você não tem acesso a esta barragem";
    static final String SESSAO_ENCERRADA = "Sua sessão foi encerrada; entre de novo";

    private static final Pattern TEMPO_LIMITE = Pattern.compile("não respondeu em (\\d+) s");

    private final Formatos formatos;

    public Mensagens(Formatos formatos) {
        this.formatos = Validacao.obrigatorio(formatos, "formatos");
    }

    /**
     * @param conectado usuário da sessão, para o perfil na mensagem de permissão (MSG-12); vazio se ninguém
     *     estiver conectado
     */
    public Mensagem de(Throwable erro, Optional<Usuario> conectado) {
        var causa = desembrulhar(Validacao.obrigatorio(erro, "erro"));
        return switch (causa) {
            case EntradaRecusadaException e -> Mensagem.aviso(e.getMessage());
            case AcessoNegadoException e -> acessoNegado(e, conectado);
            case ArquivoLeiturasInvalidoException e -> Mensagem.aviso(frase(e.getMessage()));
            case ConfiguracaoAusenteException e -> Mensagem.aviso(SEM_CONFIGURACAO);
            case BarragemNaoCadastradaException e ->
                    Mensagem.aviso("A barragem não está cadastrada neste aparelho; sincronize com a Central");
            case EntradasInvalidasException e -> Mensagem.aviso(frase(e.getMessage()));
            case RequisicaoRecusadaException e -> Mensagem.erro(FALHA_PROCESSAMENTO);
            case FalhaMotorException e -> falhaMotor(e);
            case IllegalArgumentException e -> Mensagem.aviso(frase(e.getMessage()));
            default -> Mensagem.erro(GENERICA);
        };
    }

    private Mensagem acessoNegado(AcessoNegadoException erro, Optional<Usuario> conectado) {
        var texto = erro.getMessage() == null ? "" : erro.getMessage();
        if (conectado.isEmpty() || texto.contains("não está mais ativo")) {
            return new Mensagem(Mensagem.Tipo.AVISO, SESSAO_ENCERRADA, true);
        }
        if (texto.contains("não tem acesso à barragem")) {
            return Mensagem.aviso(OUTRA_BARRAGEM);
        }
        if (texto.contains("não permite")) {
            return Mensagem.aviso("Seu perfil (" + formatos.perfil(conectado.get().perfil())
                    + ") não permite esta operação");
        }
        return Mensagem.aviso(frase(texto));
    }

    private static Mensagem falhaMotor(FalhaMotorException erro) {
        var tempo = TEMPO_LIMITE.matcher(erro.getMessage() == null ? "" : erro.getMessage());
        if (tempo.find()) {
            // MSG-23
            return Mensagem.erro("O processamento excedeu o tempo limite de " + tempo.group(1) + " s; nada foi gravado");
        }
        return Mensagem.erro(FALHA_PROCESSAMENTO);
    }

    /** Exceções que chegam embrulhadas pela execução em segundo plano. */
    private static Throwable desembrulhar(Throwable erro) {
        var atual = erro;
        while ((atual instanceof ExecutionException || atual instanceof CompletionException) && atual.getCause() != null) {
            atual = atual.getCause();
        }
        return atual;
    }

    /** Primeira letra maiúscula (o back escreve parte das mensagens em minúsculas, ex.: política de senha). */
    static String frase(String texto) {
        if (texto == null || texto.isBlank()) {
            return GENERICA;
        }
        var limpo = texto.strip();
        return Character.toUpperCase(limpo.charAt(0)) + limpo.substring(1);
    }
}
