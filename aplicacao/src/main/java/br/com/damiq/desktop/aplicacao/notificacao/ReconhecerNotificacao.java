package br.com.damiq.desktop.aplicacao.notificacao;

import br.com.damiq.desktop.aplicacao.evento.PublicadorEventos;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * O usuário conectado reconhece a notificação: ela sai da lista de abertas, e quem, quando e a observação ficam
 * registrados para auditoria (RF-06/RF-12). Quem reconhece vem da sessão (o login fica em
 * {@code reconhecida_por}, e o id em {@code atualizado_por}), nunca de um nome digitado. Um novo episódio do
 * mesmo problema abre outra notificação.
 */
public final class ReconhecerNotificacao {

    private static final Logger LOG = LoggerFactory.getLogger(ReconhecerNotificacao.class);

    private final RepositorioNotificacoes notificacoes;
    private final PublicadorEventos eventos;
    private final Clock relogio;
    private final ControleAcesso controle;

    public ReconhecerNotificacao(
            RepositorioNotificacoes notificacoes, PublicadorEventos eventos, Clock relogio, ControleAcesso controle) {
        this.notificacoes = Validacao.obrigatorio(notificacoes, "repositório de notificações");
        this.eventos = Validacao.obrigatorio(eventos, "publicador de eventos");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * @param observacao providência tomada; opcional
     * @throws AcessoNegadoException se o usuário conectado não puder reconhecer notificações ou a notificação for
     *     de outra barragem
     * @throws IllegalArgumentException se a notificação não existir
     * @throws IllegalStateException se ela já tiver sido reconhecida
     */
    public Notificacao executar(long id, String observacao) {
        // a permissão antes de buscar: quem não pode reconhecer não descobre se a notificação existe
        controle.exigir(Permissao.RECONHECER_NOTIFICACOES);
        var notificacao = notificacoes.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Notificação não encontrada: " + id));
        var usuario = controle.exigir(Permissao.RECONHECER_NOTIFICACOES, notificacao.barragem());
        var por = usuario.login().valor();
        var texto = observacao == null || observacao.isBlank() ? null : observacao.strip();

        if (!notificacoes.reconhecer(id, por, texto, relogio.instant())) {
            var existente = notificacoes.buscar(id).orElse(notificacao);
            throw new IllegalStateException("A notificação " + id + " já foi reconhecida por "
                    + existente.reconhecida().map(Notificacao.Reconhecimento::por).orElse("?"));
        }
        var reconhecida = notificacoes.buscar(id).orElseThrow();
        LOG.info("Notificação {} da barragem {} ({} {} em {}) reconhecida por {}{}",
                id, reconhecida.barragem(), reconhecida.severidade(), reconhecida.tipoAlerta(),
                reconhecida.instrumento(), por, texto == null ? "" : ": " + texto);
        eventos.publicar(new NotificacaoReconhecida(reconhecida));
        return reconhecida;
    }
}
