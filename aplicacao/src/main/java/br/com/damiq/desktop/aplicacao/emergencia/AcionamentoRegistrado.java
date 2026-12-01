package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.PapelContato;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import java.time.Instant;

/**
 * Registro de que um contato do PAE foi acionado numa emergência e, depois, se confirmou o recebimento. O contato
 * é copiado do cadastro no momento do acionamento, para o registro continuar valendo se o cadastro mudar.
 *
 * @param contato chave do contato no cadastro da barragem
 * @param nivel nível da emergência quando o contato foi acionado
 * @param meio como foi acionado (ex.: "telefone 199", "e-mail semad@go.gov.br"); opcional
 * @param acionadoPor login de quem registrou o acionamento
 * @param confirmadoEm {@code null} enquanto o recebimento não foi confirmado
 * @param confirmadoPor login de quem registrou a confirmação
 * @param quemConfirmou nome de quem, do lado do contato, confirmou o recebimento; opcional
 */
public record AcionamentoRegistrado(
        long id,
        long emergencia,
        String contato,
        String entidade,
        String responsavel,
        PapelContato papel,
        NivelEmergencia nivel,
        String meio,
        Instant acionadoEm,
        String acionadoPor,
        String observacao,
        Instant confirmadoEm,
        String confirmadoPor,
        String quemConfirmou,
        String observacaoConfirmacao) {

    public AcionamentoRegistrado {
        contato = Validacao.textoObrigatorio(contato, "contato");
        entidade = Validacao.textoObrigatorio(entidade, "entidade");
        Validacao.obrigatorio(papel, "papel do contato");
        Validacao.obrigatorio(nivel, "nível");
        Validacao.obrigatorio(acionadoEm, "momento do acionamento");
        acionadoPor = Validacao.textoObrigatorio(acionadoPor, "quem acionou");
    }

    public boolean confirmado() {
        return confirmadoEm != null;
    }
}
