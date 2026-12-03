package br.com.damiq.desktop.infraestrutura.persistencia;

import br.com.damiq.desktop.aplicacao.manutencao.RepositorioDadosTeste;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

/**
 * {@link RepositorioDadosTeste}: apaga, das tabelas filhas para as mães, os registros com {@code teste = 1} gerados
 * neste aparelho para uma barragem (cálculos, emergências, processamentos e o que vem deles) e, por último, toda a
 * auditoria de teste da barragem, inclusive a das próprias exclusões feitas aqui e a dos eventos de acesso dos
 * usuários de teste. A barragem, o cadastro dela, a configuração e os usuários ficam: são cópias da Central, e o
 * administrador que faz a limpeza pertence a ela.
 */
public final class RepositorioDadosTesteJdbc implements RepositorioDadosTeste {

    /**
     * Ordem que respeita as chaves estrangeiras, com o filtro que chega à barragem. O alerta aponta para a
     * notificação; a rejeição só chega à barragem pelo processamento.
     */
    private static final List<Map.Entry<String, String>> TABELAS = List.of(
            Map.entry("calculo", "barragem_id = ?"),
            Map.entry("emergencia_acionamento", "emergencia_id IN (SELECT id FROM emergencia WHERE barragem_id = ?)"),
            Map.entry("emergencia_documento", "emergencia_id IN (SELECT id FROM emergencia WHERE barragem_id = ?)"),
            Map.entry("emergencia", "barragem_id = ?"),
            Map.entry("alerta", "barragem_id = ?"),
            Map.entry("notificacao", "barragem_id = ?"),
            Map.entry("rejeicao", "processamento_id IN (SELECT id FROM processamento WHERE barragem_id = ?)"),
            Map.entry("lacuna", "barragem_id = ?"),
            Map.entry("medicao", "barragem_id = ?"),
            Map.entry("processamento", "barragem_id = ?"),
            // por último: as exclusões acima também geram auditoria (EXCLUSAO_FISICA), apagada aqui
            Map.entry("auditoria", "barragem_id = ?"));

    private final Jdbc jdbc;

    public RepositorioDadosTesteJdbc(DataSource fonte) {
        this.jdbc = new Jdbc(Validacao.obrigatorio(fonte, "banco de dados"));
    }

    @Override
    public Map<String, Integer> apagarDadosDeTeste(BarragemId barragem) {
        Validacao.obrigatorio(barragem, "barragem");
        return jdbc.emTransacao("apagar os dados de teste da barragem " + barragem, conexao -> {
            var apagados = new LinkedHashMap<String, Integer>();
            for (var tabela : TABELAS) {
                // nome e filtro vêm da lista fixa acima, nunca de entrada externa
                try (var comando = conexao.prepareStatement(
                        "DELETE FROM " + tabela.getKey() + " WHERE teste = 1 AND " + tabela.getValue())) {
                    comando.setString(1, barragem.valor());
                    apagados.put(tabela.getKey(), comando.executeUpdate());
                }
            }
            return apagados;
        });
    }
}
