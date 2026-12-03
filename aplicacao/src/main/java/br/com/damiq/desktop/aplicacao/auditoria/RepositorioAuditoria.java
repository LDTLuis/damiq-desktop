package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import java.util.List;

/**
 * Auditoria do banco local (RF-12). As alterações e exclusões são gravadas pelo próprio banco (gatilhos em cada
 * tabela), sem depender de quem altera; a aplicação grava só os eventos de acesso. A auditoria não se altera nem se
 * apaga, exceto a dos dados de teste, apagada junto com eles.
 */
public interface RepositorioAuditoria {

    /**
     * Grava um evento de acesso, no momento atual e em nome do usuário corrente (o "sistema" se ninguém estiver
     * conectado, como numa senha errada). A barragem e a marcação de teste vêm do usuário do evento.
     *
     * @param login login digitado (pode ser um que não existe)
     * @param usuario usuário do evento; vazio para login desconhecido
     */
    void registrarAcesso(EventoAcesso evento, String login, UsuarioId usuario);

    /**
     * Auditoria da barragem, das mais recentes para as mais antigas. Inclui as tentativas de entrada com login
     * desconhecido neste aparelho, que não têm barragem.
     */
    List<RegistroAuditoria> listar(BarragemId barragem, FiltroAuditoria filtro);

    /** Toda a história de um registro da barragem, da mais antiga para a mais recente. */
    List<RegistroAuditoria> historico(BarragemId barragem, String tabela, String registro);
}
