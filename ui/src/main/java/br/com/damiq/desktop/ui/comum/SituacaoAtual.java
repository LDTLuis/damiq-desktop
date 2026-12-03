package br.com.damiq.desktop.ui.comum;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Resumo da situação da barragem compartilhado entre a Visão geral (que consulta) e a janela principal (que mostra o
 * nível do PAE na barra de contexto e o contador de notificações no trilho), sem consultar duas vezes.
 */
public final class SituacaoAtual {

    private final StringProperty nivelPae = new SimpleStringProperty("SEM PROCESSAMENTO");
    private final StringProperty nivelPaeEstilo = new SimpleStringProperty("pae-sem");
    private final IntegerProperty notificacoesAbertas = new SimpleIntegerProperty();

    /** @param nivelResposta 0 a 3, ou {@code null} se ainda não houve processamento */
    public void atualizar(Integer nivelResposta, int notificacoes, Formatos formatos) {
        if (nivelResposta == null) {
            nivelPae.set("SEM PROCESSAMENTO");
            nivelPaeEstilo.set("pae-sem");
        } else {
            nivelPae.set(formatos.nivelRespostaCaixaAlta(nivelResposta));
            nivelPaeEstilo.set("pae-" + nivelResposta);
        }
        notificacoesAbertas.set(notificacoes);
    }

    /** Ex.: "NÍVEL 2 – AMARELO". */
    public StringProperty nivelPaeProperty() {
        return nivelPae;
    }

    /** Classe CSS do quadrado com a cor do PAE: "pae-0" a "pae-3" ou "pae-sem". */
    public StringProperty nivelPaeEstiloProperty() {
        return nivelPaeEstilo;
    }

    public IntegerProperty notificacoesAbertasProperty() {
        return notificacoesAbertas;
    }
}
