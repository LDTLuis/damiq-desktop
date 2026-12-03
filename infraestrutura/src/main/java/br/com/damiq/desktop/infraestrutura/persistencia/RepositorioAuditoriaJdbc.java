package br.com.damiq.desktop.infraestrutura.persistencia;

import br.com.damiq.desktop.aplicacao.auditoria.AlteracaoCampo;
import br.com.damiq.desktop.aplicacao.auditoria.EventoAcesso;
import br.com.damiq.desktop.aplicacao.auditoria.FiltroAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.OperacaoAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.RegistroAuditoria;
import br.com.damiq.desktop.aplicacao.auditoria.RepositorioAuditoria;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link RepositorioAuditoria} na tabela {@code auditoria} (migração V10). As alterações e exclusões são gravadas
 * pelos gatilhos de cada tabela; aqui só se gravam os eventos de acesso e se consulta. O responsável é o {@code
 * criado_por} e o momento, o {@code criado_em}.
 */
public final class RepositorioAuditoriaJdbc implements RepositorioAuditoria {

    /** Tamanho máximo do login digitado guardado (uma tentativa pode ter qualquer texto). */
    static final int TAMANHO_MAXIMO_LOGIN = 100;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String CONSULTA = """
            SELECT a.id, a.criado_em, a.barragem_id, a.tabela, a.registro, a.operacao, a.evento, a.alteracoes,
                   a.login, u.login AS responsavel_login, u.nome AS responsavel_nome, a.teste
            FROM auditoria a LEFT JOIN usuario u ON u.id = a.criado_por
            """;

    private final Jdbc jdbc;
    private final Autoria autoria;

    public RepositorioAuditoriaJdbc(javax.sql.DataSource fonte, Autoria autoria) {
        this.jdbc = new Jdbc(Validacao.obrigatorio(fonte, "banco de dados"));
        this.autoria = Validacao.obrigatorio(autoria, "autoria");
    }

    @Override
    public void registrarAcesso(EventoAcesso evento, String login, UsuarioId usuario) {
        Validacao.obrigatorio(evento, "evento");
        jdbc.executar("registrar o evento de acesso " + evento, conexao -> {
            // a barragem e a marcação de teste vêm do usuário do evento (nenhum, no login desconhecido)
            try (var comando = conexao.prepareStatement("""
                    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, evento, login,
                        criado_em, criado_por, atualizado_em, atualizado_por, teste)
                    SELECT u.barragem_id, 'usuario', CAST(u.id AS TEXT), 'ACESSO', ?, ?, ?, ?, ?, ?,
                           coalesce(u.teste, 0)
                    FROM (SELECT 1) LEFT JOIN usuario u ON u.id = ?
                    """)) {
                var agora = autoria.agora();
                comando.setString(1, evento.name());
                comando.setString(2, recortar(login));
                comando.setString(3, agora);
                comando.setLong(4, autoria.usuario());
                comando.setString(5, agora);
                comando.setLong(6, autoria.usuario());
                if (usuario == null) {
                    comando.setNull(7, java.sql.Types.INTEGER);
                } else {
                    comando.setLong(7, usuario.valor());
                }
                return comando.executeUpdate();
            }
        });
    }

    @Override
    public List<RegistroAuditoria> listar(BarragemId barragem, FiltroAuditoria filtro) {
        Validacao.obrigatorio(barragem, "barragem");
        Validacao.obrigatorio(filtro, "filtro");
        var sql = new StringBuilder(CONSULTA)
                // tentativas com login desconhecido não têm barragem: são deste aparelho e aparecem para todas
                .append("WHERE (a.barragem_id = ? OR (a.barragem_id IS NULL AND a.evento = 'LOGIN_DESCONHECIDO'))");
        var parametros = new ArrayList<Object>();
        parametros.add(barragem.valor());
        if (filtro.periodo() != null) {
            sql.append(" AND a.criado_em BETWEEN ? AND ?");
            parametros.add(BancoDados.data(filtro.periodo().inicio()));
            parametros.add(BancoDados.data(filtro.periodo().fim()));
        }
        if (filtro.tabela() != null) {
            sql.append(" AND a.tabela = ?");
            parametros.add(filtro.tabela());
        }
        if (filtro.registro() != null) {
            sql.append(" AND a.registro = ?");
            parametros.add(filtro.registro());
        }
        if (filtro.responsavel() != null) {
            sql.append(" AND a.criado_por = ?");
            parametros.add(filtro.responsavel().valor());
        }
        if (filtro.operacao() != null) {
            sql.append(" AND a.operacao = ?");
            parametros.add(filtro.operacao().name());
        }
        sql.append(" ORDER BY a.criado_em DESC, a.id DESC LIMIT ?");
        parametros.add(filtro.limite());
        return consultar("consultar a auditoria da barragem " + barragem, sql.toString(), parametros);
    }

    @Override
    public List<RegistroAuditoria> historico(BarragemId barragem, String tabela, String registro) {
        Validacao.obrigatorio(barragem, "barragem");
        return consultar("consultar a história do registro " + tabela + " " + registro,
                CONSULTA + "WHERE a.barragem_id = ? AND a.tabela = ? AND a.registro = ? ORDER BY a.criado_em, a.id",
                List.of(barragem.valor(), Validacao.textoObrigatorio(tabela, "tabela"),
                        Validacao.textoObrigatorio(registro, "registro")));
    }

    private List<RegistroAuditoria> consultar(String descricao, String sql, List<Object> parametros) {
        return jdbc.executar(descricao, conexao -> {
            try (var consulta = conexao.prepareStatement(sql)) {
                for (int i = 0; i < parametros.size(); i++) {
                    consulta.setObject(i + 1, parametros.get(i));
                }
                try (var linhas = consulta.executeQuery()) {
                    var registros = new ArrayList<RegistroAuditoria>();
                    while (linhas.next()) {
                        registros.add(registro(linhas));
                    }
                    return registros;
                }
            }
        });
    }

    private static RegistroAuditoria registro(ResultSet linha) throws SQLException {
        var barragem = linha.getString("barragem_id");
        var evento = linha.getString("evento");
        var login = linha.getString("responsavel_login");
        var nome = linha.getString("responsavel_nome");
        return new RegistroAuditoria(
                linha.getLong("id"),
                Instant.parse(linha.getString("criado_em")),
                barragem == null ? null : new BarragemId(barragem),
                linha.getString("tabela"),
                linha.getString("registro"),
                OperacaoAuditoria.valueOf(linha.getString("operacao")),
                evento == null ? null : EventoAcesso.valueOf(evento),
                alteracoes(linha.getString("alteracoes")),
                linha.getString("login"),
                // o usuário "sistema" não tem login: aparece pelo nome
                login != null ? login : nome,
                nome,
                linha.getInt("teste") == 1);
    }

    /** {@code {"campo": {"antes": ..., "depois": ...}}} → lista, na ordem das colunas da tabela. */
    static List<AlteracaoCampo> alteracoes(String json) {
        if (json == null) {
            return List.of();
        }
        var alteracoes = new ArrayList<AlteracaoCampo>();
        for (var campo : JSON.readTree(json).properties()) {
            alteracoes.add(new AlteracaoCampo(campo.getKey(), texto(campo.getValue().get("antes")),
                    texto(campo.getValue().get("depois"))));
        }
        return alteracoes;
    }

    private static String texto(JsonNode valor) {
        if (valor == null || valor.isNull()) {
            return null;
        }
        return valor.isValueNode() ? valor.asString() : valor.toString();
    }

    private static String recortar(String login) {
        if (login == null) {
            return null;
        }
        var limpo = login.strip();
        return limpo.length() <= TAMANHO_MAXIMO_LOGIN ? limpo : limpo.substring(0, TAMANHO_MAXIMO_LOGIN);
    }
}
