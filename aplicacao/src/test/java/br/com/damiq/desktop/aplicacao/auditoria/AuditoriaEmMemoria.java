package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.aplicacao.usuario.UsuarioCorrente;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import java.util.ArrayList;
import java.util.List;

/** Guarda os eventos de acesso em memória, com o usuário corrente como responsável. */
public final class AuditoriaEmMemoria implements RepositorioAuditoria {

    /** Um evento gravado. */
    public record Evento(EventoAcesso evento, String login, UsuarioId usuario, UsuarioId responsavel) {}

    private final UsuarioCorrente corrente;
    private final List<Evento> eventos = new ArrayList<>();

    public AuditoriaEmMemoria(UsuarioCorrente corrente) {
        this.corrente = corrente;
    }

    public List<Evento> eventos() {
        return List.copyOf(eventos);
    }

    public List<EventoAcesso> tipos() {
        return eventos.stream().map(Evento::evento).toList();
    }

    @Override
    public void registrarAcesso(EventoAcesso evento, String login, UsuarioId usuario) {
        eventos.add(new Evento(evento, login, usuario, corrente.id()));
    }

    @Override
    public List<RegistroAuditoria> listar(BarragemId barragem, FiltroAuditoria filtro) {
        return List.of();
    }

    @Override
    public List<RegistroAuditoria> historico(BarragemId barragem, String tabela, String registro) {
        return List.of();
    }
}
