package br.com.damiq.desktop.ui.principal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.dominio.barragem.Barragem;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.ui.Exemplos;
import br.com.damiq.desktop.ui.comum.Formatos;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PrincipalModeloTest {

    private final PrincipalModelo modelo = new PrincipalModelo(new Formatos());
    private final Barragem barragemTeste = new Barragem(Exemplos.BARRAGEM, "Barragem de Demonstração", true);

    @Test
    void barraDeContextoComUsuarioEBarragem() {
        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste, Optional.of("1.0.1"));

        assertEquals("Fulana de Tal", modelo.usuarioProperty().get());
        assertEquals("Engenheiro", modelo.perfilProperty().get());
        assertEquals("engenheiro.demo · Barragem de Demonstração", modelo.identificacaoProperty().get());
        assertEquals("Barragem de Demonstração", modelo.barragemProperty().get());
        assertTrue(modelo.barragemTesteProperty().get());
        assertEquals(ItemMenu.VISAO_GERAL, modelo.selecionadoProperty().get());
    }

    @Test
    void barraDeStatusComOMotor() {
        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste, Optional.of("1.0.1"));
        assertEquals("● motor de cálculo 1.0.1", modelo.motorProperty().get());
        assertTrue(modelo.motorDisponivelProperty().get());

        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste, Optional.empty());
        assertEquals("✕ motor de cálculo indisponível", modelo.motorProperty().get());
        assertFalse(modelo.motorDisponivelProperty().get());
    }

    @Test
    void barraDeStatusEsconde() {
        assertTrue(modelo.barraStatusVisivelProperty().get());
        modelo.alternarBarraStatus();
        assertFalse(modelo.barraStatusVisivelProperty().get());
        modelo.alternarBarraStatus();
        assertTrue(modelo.barraStatusVisivelProperty().get());
    }

    @Test
    void trilhoConformeAsPermissoesSemConfiguracoes() {
        modelo.carregar(Exemplos.usuario(Perfil.ADMINISTRADOR), barragemTeste, Optional.empty());
        assertEquals(List.of(ItemMenu.VISAO_GERAL, ItemMenu.NOTIFICACOES, ItemMenu.EMERGENCIA, ItemMenu.CALCULOS,
                ItemMenu.AUDITORIA, ItemMenu.ADMINISTRACAO), modelo.itens());

        modelo.carregar(Exemplos.usuario(Perfil.ENGENHEIRO), barragemTeste, Optional.empty());
        assertEquals(List.of(ItemMenu.VISAO_GERAL, ItemMenu.NOTIFICACOES, ItemMenu.EMERGENCIA, ItemMenu.CALCULOS),
                modelo.itens());

        modelo.carregar(Exemplos.usuario(Perfil.TECNICO_CAMPO), barragemTeste, Optional.empty());
        assertEquals(List.of(ItemMenu.VISAO_GERAL, ItemMenu.NOTIFICACOES, ItemMenu.EMERGENCIA), modelo.itens());
    }

    @Test
    void configuracoesNoPeDoTrilhoParaTodos() {
        assertTrue(ItemMenu.CONFIGURACOES.rodape());
        assertTrue(ItemMenu.CONFIGURACOES.visivelPara(Exemplos.usuario(Perfil.TECNICO_CAMPO)));
        assertTrue(ItemMenu.CONFIGURACOES.disponivel());
    }

    @Test
    void permissoesAjustadasNaCentral() {
        var tecnicoComCalculos = Exemplos.usuario(
                Perfil.TECNICO_CAMPO, false, PermissoesIndividuais.liberando(Permissao.EXECUTAR_CALCULOS));
        modelo.carregar(tecnicoComCalculos, barragemTeste, Optional.empty());
        assertTrue(modelo.itens().contains(ItemMenu.CALCULOS));

        var adminSemAdministracao = Exemplos.usuario(Perfil.ADMINISTRADOR, false, PermissoesIndividuais.retirando(
                Permissao.DESBLOQUEAR_USUARIOS, Permissao.APAGAR_DADOS_TESTE, Permissao.EXCLUIR_BARRAGEM));
        modelo.carregar(adminSemAdministracao, barragemTeste, Optional.empty());
        assertFalse(modelo.itens().contains(ItemMenu.ADMINISTRACAO));
    }

    @Test
    void soAbreTelasQueJaExistem() {
        modelo.carregar(Exemplos.usuario(Perfil.ADMINISTRADOR), barragemTeste, Optional.empty());

        assertFalse(modelo.abrir(ItemMenu.AUDITORIA));
        assertEquals(ItemMenu.VISAO_GERAL, modelo.selecionadoProperty().get());
        assertTrue(modelo.abrir(ItemMenu.CONFIGURACOES));
        assertEquals(ItemMenu.CONFIGURACOES, modelo.selecionadoProperty().get());

        for (var item : ItemMenu.values()) {
            assertEquals(item == ItemMenu.VISAO_GERAL || item == ItemMenu.CONFIGURACOES, item.disponivel(), item.name());
        }
    }
}
