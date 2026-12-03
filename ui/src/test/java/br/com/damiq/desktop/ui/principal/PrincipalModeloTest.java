package br.com.damiq.desktop.ui.principal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.ui.Exemplos;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrincipalModeloTest {

    private final PrincipalModelo modelo = new PrincipalModelo(new Formatos());
    private final Barragem barragemTeste = new Barragem(Exemplos.BARRAGEM, "Barragem de Demonstração", true);

    @Test
    void cabecalhoComUsuarioEBarragem() {
        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste);

        assertEquals("Fulana de Tal · Engenheiro", modelo.usuarioProperty().get());
        assertEquals("Barragem de Demonstração", modelo.barragemProperty().get());
        assertTrue(modelo.barragemTesteProperty().get());
        assertEquals(ItemMenu.PAINEL, modelo.selecionadoProperty().get());
    }

    @Test
    void menuConformeAsPermissoes() {
        modelo.carregar(Exemplos.usuario(Perfil.ADMINISTRADOR), barragemTeste);
        assertEquals(List.of(ItemMenu.values()), modelo.itens());

        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste);
        assertEquals(List.of(ItemMenu.PAINEL, ItemMenu.NOTIFICACOES, ItemMenu.EMERGENCIA, ItemMenu.CALCULOS), modelo.itens());

        modelo.carregar(Exemplos.usuario(Perfil.TECNICO_CAMPO), barragemTeste);
        assertEquals(List.of(ItemMenu.PAINEL, ItemMenu.NOTIFICACOES, ItemMenu.EMERGENCIA), modelo.itens());
    }

    @Test
    void permissoesAjustadasNaCentral() {
        var tecnicoComCalculos = Exemplos.usuario(
                Perfil.TECNICO_CAMPO, false, PermissoesIndividuais.liberando(Permissao.EXECUTAR_CALCULOS));
        modelo.carregar(tecnicoComCalculos, barragemTeste);
        assertTrue(modelo.itens().contains(ItemMenu.CALCULOS));

        var adminSemAdministracao = Exemplos.usuario(Perfil.ADMINISTRADOR, false, PermissoesIndividuais.retirando(
                Permissao.DESBLOQUEAR_USUARIOS, Permissao.APAGAR_DADOS_TESTE, Permissao.EXCLUIR_BARRAGEM));
        modelo.carregar(adminSemAdministracao, barragemTeste);
        assertTrue(!modelo.itens().contains(ItemMenu.ADMINISTRACAO));
    }

    @Test
    void soOPainelEstaDisponivelNestaEntrega() {
        for (var item : ItemMenu.values()) {
            assertEquals(item == ItemMenu.PAINEL, item.disponivel(), item.name());
        }
    }
}
