package br.com.damiq.desktop.aplicacao.usuario;

import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Login;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;

/** Controle de acesso real com alguém conectado, para os testes dos casos de uso de outros pacotes. */
public final class AcessoDeTeste {

    private AcessoDeTeste() {}

    public static Usuario usuario(String login, BarragemId barragem, Perfil perfil) {
        return new Usuario(new UsuarioId(Math.abs(login.hashCode() % 1000) + 2), barragem, new Login(login), perfil,
                login, login + "@x.com", null, null, perfil.exigeRegistroProfissional() ? "CREA-GO 1/D" : null, false,
                0, false, null);
    }

    /** Usuário com permissões liberadas ou retiradas em relação ao perfil. */
    public static Usuario usuario(String login, BarragemId barragem, Perfil perfil, PermissoesIndividuais ajustes) {
        var u = usuario(login, barragem, perfil);
        return new Usuario(u.id(), u.barragem(), u.login(), u.perfil(), u.nome(), u.email(), u.telefone(), u.cargo(),
                u.registroProfissional(), u.bloqueado(), u.tentativasFalhas(), u.trocarSenha(), u.ultimoAcesso(),
                ajustes);
    }

    /** Controle de acesso com {@code usuario} conectado. */
    public static ControleAcesso conectado(Usuario usuario) {
        var sessao = new Sessao();
        sessao.iniciar(usuario);
        return new ControleAcesso(sessao);
    }

    public static ControleAcesso conectado(String login, BarragemId barragem, Perfil perfil) {
        return conectado(usuario(login, barragem, perfil));
    }

    /** Controle de acesso sem ninguém conectado. */
    public static ControleAcesso semNinguem() {
        return new ControleAcesso(new Sessao());
    }
}
