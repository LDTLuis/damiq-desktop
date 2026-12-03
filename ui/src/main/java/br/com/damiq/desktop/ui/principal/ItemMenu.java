package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import java.util.Set;

/**
 * Item do menu lateral: aparece se o usuário tem ao menos uma das permissões da tela. O back confere de novo em
 * cada caso de uso; esconder o item é conforto, não segurança.
 */
public enum ItemMenu {
    PAINEL("Painel", true, Set.of(Permissao.CONSULTAR_DADOS)),
    NOTIFICACOES("Notificações", false, Set.of(Permissao.CONSULTAR_DADOS)),
    EMERGENCIA("Emergência do PAE", false, Set.of(Permissao.GERIR_EMERGENCIA, Permissao.REGISTRAR_ACIONAMENTOS)),
    CALCULOS("Cálculos", false, Set.of(Permissao.EXECUTAR_CALCULOS)),
    AUDITORIA("Auditoria", false, Set.of(Permissao.CONSULTAR_AUDITORIA)),
    ADMINISTRACAO("Administração", false,
            Set.of(Permissao.DESBLOQUEAR_USUARIOS, Permissao.APAGAR_DADOS_TESTE, Permissao.EXCLUIR_BARRAGEM));

    private final String rotulo;
    private final boolean disponivel;
    private final Set<Permissao> permissoes;

    ItemMenu(String rotulo, boolean disponivel, Set<Permissao> permissoes) {
        this.rotulo = rotulo;
        this.disponivel = disponivel;
        this.permissoes = permissoes;
    }

    public String rotulo() {
        return rotulo;
    }

    /** A tela já existe no front; as demais aparecem desativadas até a entrega delas. */
    public boolean disponivel() {
        return disponivel;
    }

    public boolean visivelPara(Usuario usuario) {
        return permissoes.stream().anyMatch(usuario::permite);
    }
}
