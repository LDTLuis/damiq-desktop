package br.com.damiq.desktop.aplicacao.barragem;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExcluirBarragemTest {

    private static final BarragemId JOAO_LEITE = new BarragemId("joao-leite");
    private static final BarragemId OUTRA = new BarragemId("serra-mesa");

    @Mock
    private RepositorioBarragens barragens;

    private ExcluirBarragem excluir(Perfil perfil, BarragemId barragemDoUsuario) {
        return new ExcluirBarragem(barragens, AcessoDeTeste.conectado("ana", barragemDoUsuario, perfil));
    }

    @Test
    void excluiLogicamente() {
        when(barragens.excluir(JOAO_LEITE)).thenReturn(true);

        excluir(Perfil.ADMINISTRADOR, JOAO_LEITE).executar(JOAO_LEITE);

        verify(barragens).excluir(JOAO_LEITE);
    }

    @Test
    void barragemInexistenteOuJaExcluida() {
        when(barragens.excluir(JOAO_LEITE)).thenReturn(false);

        assertThrows(BarragemNaoCadastradaException.class,
                () -> excluir(Perfil.ADMINISTRADOR, JOAO_LEITE).executar(JOAO_LEITE));
    }

    @Test
    void soOAdministradorDaPropriaBarragem() {
        assertThrows(AcessoNegadoException.class, () -> excluir(Perfil.ENGENHEIRO, JOAO_LEITE).executar(JOAO_LEITE));
        assertThrows(AcessoNegadoException.class, () -> excluir(Perfil.ADMINISTRADOR, OUTRA).executar(JOAO_LEITE));
        assertThrows(AcessoNegadoException.class,
                () -> new ExcluirBarragem(barragens, AcessoDeTeste.semNinguem()).executar(JOAO_LEITE));
        verifyNoInteractions(barragens);
    }
}
