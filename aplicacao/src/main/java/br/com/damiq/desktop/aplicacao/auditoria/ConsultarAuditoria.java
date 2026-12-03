package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.List;

/**
 * Consulta da auditoria da barragem (RF-12): quem alterou ou excluiu o quê, quando, com os valores antes e depois,
 * e os eventos de acesso (entradas, senhas erradas, bloqueios, desbloqueios, trocas de senha). Exige {@link
 * Permissao#CONSULTAR_AUDITORIA} (padrão do administrador; a Central pode liberá-la para engenheiros) na barragem.
 */
public final class ConsultarAuditoria {

    private final RepositorioAuditoria auditoria;
    private final ControleAcesso controle;

    public ConsultarAuditoria(RepositorioAuditoria auditoria, ControleAcesso controle) {
        this.auditoria = Validacao.obrigatorio(auditoria, "repositório da auditoria");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Alterações da barragem que atendem ao filtro, das mais recentes para as mais antigas.
     *
     * @param filtro {@link FiltroAuditoria#TUDO} para não filtrar
     * @throws AcessoNegadoException se o usuário conectado não puder consultar a auditoria dessa barragem
     */
    public List<RegistroAuditoria> listar(BarragemId barragem, FiltroAuditoria filtro) {
        exigirAcesso(barragem);
        return auditoria.listar(barragem, Validacao.obrigatorio(filtro, "filtro"));
    }

    /**
     * História de um registro (ex.: a notificação 12), da alteração mais antiga para a mais recente.
     *
     * @param tabela tabela do registro (ex.: {@code notificacao})
     * @param registro id do registro, em texto
     * @throws AcessoNegadoException se o usuário conectado não puder consultar a auditoria dessa barragem
     */
    public List<RegistroAuditoria> historico(BarragemId barragem, String tabela, String registro) {
        exigirAcesso(barragem);
        return auditoria.historico(barragem, Validacao.textoObrigatorio(tabela, "tabela"),
                Validacao.textoObrigatorio(registro, "registro"));
    }

    private void exigirAcesso(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_AUDITORIA, Validacao.obrigatorio(barragem, "barragem"));
    }
}
