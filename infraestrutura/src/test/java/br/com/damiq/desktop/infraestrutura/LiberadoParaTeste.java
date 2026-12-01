package br.com.damiq.desktop.infraestrutura;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Login;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;

/**
 * Controle de acesso que libera tudo, em nome de {@code login}, para os testes de integração. As regras de acesso
 * são testadas na camada de aplicação; aqui interessa o caminho até o banco e o motor.
 */
public final class LiberadoParaTeste {

    private LiberadoParaTeste() {}

    public static ControleAcesso como(String login, BarragemId barragem) {
        var usuario = new Usuario(new UsuarioId(2), barragem, new Login(login), Perfil.ADMINISTRADOR, login,
                login + "@x.com", null, null, null, false, 0, false, null);
        var controle = mock(ControleAcesso.class);
        when(controle.exigir(any())).thenReturn(usuario);
        when(controle.exigir(any(), any())).thenReturn(usuario);
        return controle;
    }
}
