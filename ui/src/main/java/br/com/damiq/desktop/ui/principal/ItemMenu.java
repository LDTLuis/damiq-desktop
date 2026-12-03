package br.com.damiq.desktop.ui.principal;

import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import java.util.Set;

/**
 * Item do trilho de módulos: aparece se o usuário tem ao menos uma das permissões da tela (sem permissões = sempre).
 * O back confere de novo em cada caso de uso; esconder o item é conforto, não segurança. Configurações fica no pé
 * do trilho.
 */
public enum ItemMenu {
    VISAO_GERAL("Visão geral", "painel/painel.fxml", Set.of(Permissao.CONSULTAR_DADOS),
            "M3 3h7v9H3zM14 3h7v5h-7zM14 12h7v9h-7zM3 16h7v5H3z"),
    NOTIFICACOES("Notificações", null, Set.of(Permissao.CONSULTAR_DADOS),
            "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0"),
    EMERGENCIA("Emergência", null, Set.of(Permissao.GERIR_EMERGENCIA, Permissao.REGISTRAR_ACIONAMENTOS),
            "M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01"),
    CALCULOS("Cálculos", null, Set.of(Permissao.EXECUTAR_CALCULOS),
            "M4 2h16v20H4zM8 6h8M8 11h2M14 11h2M8 15h2M14 15h2M8 19h2M14 19h2"),
    AUDITORIA("Auditoria", null, Set.of(Permissao.CONSULTAR_AUDITORIA),
            "M9 11l3 3 8-8M20 12v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h9"),
    ADMINISTRACAO("Administração", null,
            Set.of(Permissao.DESBLOQUEAR_USUARIOS, Permissao.APAGAR_DADOS_TESTE, Permissao.EXCLUIR_BARRAGEM),
            "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"),
    CONFIGURACOES("Configurações", "configuracao/configuracoes.fxml", Set.of(),
            "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z");

    private final String rotulo;
    private final String visao;
    private final Set<Permissao> permissoes;
    private final String icone;

    ItemMenu(String rotulo, String visao, Set<Permissao> permissoes, String icone) {
        this.rotulo = rotulo;
        this.visao = visao;
        this.permissoes = permissoes;
        this.icone = icone;
    }

    public String rotulo() {
        return rotulo;
    }

    /** FXML da tela, relativo aos recursos do {@code ui}; nulo se a tela ainda não existe. */
    public String visao() {
        return visao;
    }

    /** A tela já existe no front; as demais aparecem desativadas até a entrega delas. */
    public boolean disponivel() {
        return visao != null;
    }

    /** Fica no pé do trilho, separado dos módulos. */
    public boolean rodape() {
        return this == CONFIGURACOES;
    }

    /** Caminho SVG do ícone (traço, caixa de 24 × 24). */
    public String icone() {
        return icone;
    }

    public boolean visivelPara(Usuario usuario) {
        return permissoes.isEmpty() || permissoes.stream().anyMatch(usuario::permite);
    }
}
