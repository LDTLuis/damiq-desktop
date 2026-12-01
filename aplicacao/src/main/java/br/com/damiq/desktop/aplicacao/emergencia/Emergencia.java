package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import java.time.Instant;
import java.util.Optional;

/**
 * Emergência do PAE declarada numa barragem (RF-06/RF-08): do início ao encerramento, com o nível atual.
 *
 * @param descricao situação e causa, como foram descritas na declaração (atualizada a cada mudança de nível)
 * @param medidas medidas adotadas; {@code null} = o texto padrão do PAE
 * @param notificacao notificação que motivou a declaração; {@code null} se foi declarada sem uma
 * @param iniciadaPor login de quem declarou
 * @param proximaComunicacaoEm quando vence a nova comunicação prometida na última mensagem; {@code null} = sem prazo
 * @param encerradaEm {@code null} enquanto aberta
 */
public record Emergencia(
        long id,
        BarragemId barragem,
        NivelEmergencia nivel,
        String descricao,
        String medidas,
        Long notificacao,
        Instant iniciadaEm,
        String iniciadaPor,
        Instant proximaComunicacaoEm,
        Instant encerradaEm,
        String encerradaPor,
        String observacaoEncerramento) {

    public Emergencia {
        Validacao.obrigatorio(barragem, "barragem");
        Validacao.obrigatorio(nivel, "nível");
        descricao = Validacao.textoObrigatorio(descricao, "descrição da situação");
        Validacao.obrigatorio(iniciadaEm, "início");
        iniciadaPor = Validacao.textoObrigatorio(iniciadaPor, "quem declarou");
    }

    public boolean aberta() {
        return encerradaEm == null;
    }

    public Optional<Instant> encerradaEmOpcional() {
        return Optional.ofNullable(encerradaEm);
    }
}
