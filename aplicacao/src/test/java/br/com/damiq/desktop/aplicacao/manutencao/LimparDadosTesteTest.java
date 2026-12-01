package br.com.damiq.desktop.aplicacao.manutencao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.damiq.desktop.aplicacao.usuario.AcessoDeTeste;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LimparDadosTesteTest {

    private static final BarragemId UAT = new BarragemId("uat");

    private final RepositorioDadosTeste dados = mock(RepositorioDadosTeste.class);

    @Test
    void apagaSoOsDadosDaBarragemDoAdministrador() {
        when(dados.apagarDadosDeTeste(UAT)).thenReturn(Map.of("medicao", 3));

        var apagados = new LimparDadosTeste(dados, AcessoDeTeste.conectado("admin", UAT, Perfil.ADMINISTRADOR))
                .executar();

        assertEquals(Map.of("medicao", 3), apagados);
    }

    @Test
    void soOAdministrador() {
        assertThrows(AcessoNegadoException.class,
                () -> new LimparDadosTeste(dados, AcessoDeTeste.conectado("eng", UAT, Perfil.ENGENHEIRO)).executar());
        assertThrows(AcessoNegadoException.class, () -> new LimparDadosTeste(dados, AcessoDeTeste.semNinguem()).executar());
        verifyNoInteractions(dados);
    }
}
