package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.aplicacao.notificacao.Acionamento;
import br.com.damiq.desktop.dominio.Validacao;
import java.util.List;
import java.util.Optional;

/**
 * Uma emergência com tudo o que a tela mostra: os documentos emitidos, os acionamentos registrados, quem acionar
 * no nível atual e o que ainda falta fazer.
 *
 * @param documentos do mais antigo ao mais novo
 * @param acionamentos do mais antigo ao mais novo
 * @param aAcionar quem o PAE manda acionar no nível atual; {@code null} depois do encerramento
 * @param pendencias o que falta, em texto para a tela (contato não acionado, recebimento não confirmado, nova
 *     comunicação atrasada, contato faltando no cadastro); vazia depois do encerramento
 */
public record EmergenciaCompleta(
        Emergencia emergencia,
        List<DocumentoEmitido> documentos,
        List<AcionamentoRegistrado> acionamentos,
        Acionamento aAcionar,
        List<String> pendencias) {

    public EmergenciaCompleta {
        Validacao.obrigatorio(emergencia, "emergência");
        documentos = List.copyOf(Validacao.obrigatorio(documentos, "documentos"));
        acionamentos = List.copyOf(Validacao.obrigatorio(acionamentos, "acionamentos"));
        pendencias = List.copyOf(Validacao.obrigatorio(pendencias, "pendências"));
    }

    public Optional<Acionamento> aAcionarOpcional() {
        return Optional.ofNullable(aAcionar);
    }
}
