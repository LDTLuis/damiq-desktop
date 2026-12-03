package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;

/**
 * Texto a mostrar ao usuário no lugar de uma exceção.
 *
 * @param voltarParaEntrar a sessão acabou (ninguém conectado ou usuário inativo): a tela deve voltar para Entrar
 */
public record Mensagem(Tipo tipo, String texto, boolean voltarParaEntrar) {

    public enum Tipo {
        /** Algo que o usuário pode corrigir ou precisa saber (permissão, arquivo, cadastro). */
        AVISO,
        /** Falha que não depende do usuário (motor, banco, disco); o detalhe vai para o log. */
        ERRO
    }

    public Mensagem {
        Validacao.obrigatorio(tipo, "tipo da mensagem");
        texto = Validacao.textoObrigatorio(texto, "texto da mensagem");
    }

    public static Mensagem aviso(String texto) {
        return new Mensagem(Tipo.AVISO, texto, false);
    }

    public static Mensagem erro(String texto) {
        return new Mensagem(Tipo.ERRO, texto, false);
    }
}
