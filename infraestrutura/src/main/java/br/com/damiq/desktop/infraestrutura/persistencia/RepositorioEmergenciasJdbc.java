package br.com.damiq.desktop.infraestrutura.persistencia;

import br.com.damiq.desktop.aplicacao.emergencia.AcionamentoRegistrado;
import br.com.damiq.desktop.aplicacao.emergencia.DocumentoEmitido;
import br.com.damiq.desktop.aplicacao.emergencia.Emergencia;
import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.ContatoBarragem;
import br.com.damiq.desktop.dominio.barragem.PapelContato;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * {@link RepositorioEmergencias} nas tabelas {@code emergencia}, {@code emergencia_documento} e
 * {@code emergencia_acionamento}. Quem declarou, emitiu ou acionou é o {@code criado_por}, lido pelo login.
 */
public final class RepositorioEmergenciasJdbc implements RepositorioEmergencias {

    private static final String SELECIONAR_EMERGENCIA = """
            SELECT e.id, e.barragem_id, e.nivel, e.descricao, e.medidas, e.notificacao_id, e.iniciada_em,
                   coalesce(ui.login, ui.nome) AS iniciada_por, e.proxima_comunicacao_em, e.encerrada_em,
                   coalesce(ue.login, ue.nome) AS encerrada_por, e.observacao_encerramento
            FROM emergencia e
            JOIN usuario ui ON ui.id = e.criado_por
            LEFT JOIN usuario ue ON ue.id = e.encerrada_por
            """;

    private static final String SELECIONAR_ACIONAMENTO = """
            SELECT a.id, a.emergencia_id, a.contato, a.entidade, a.responsavel, a.papel, a.nivel, a.meio,
                   a.acionado_em, coalesce(ua.login, ua.nome) AS acionado_por, a.observacao, a.confirmado_em,
                   coalesce(uc.login, uc.nome) AS confirmado_por, a.quem_confirmou, a.observacao_confirmacao
            FROM emergencia_acionamento a
            JOIN emergencia e ON e.id = a.emergencia_id
            JOIN usuario ua ON ua.id = a.criado_por
            LEFT JOIN usuario uc ON uc.id = a.confirmado_por
            """;

    private final Jdbc jdbc;
    private final Autoria autoria;

    public RepositorioEmergenciasJdbc(DataSource fonte, Autoria autoria) {
        this.jdbc = new Jdbc(Validacao.obrigatorio(fonte, "banco de dados"));
        this.autoria = Validacao.obrigatorio(autoria, "autoria");
    }

    @Override
    public long abrir(BarragemId barragem, NivelEmergencia nivel, String descricao, String medidas, Long notificacao,
            Instant iniciadaEm, Instant proximaComunicacaoEm, List<NovoDocumento> documentos) {
        return jdbc.emTransacao("declarar a emergência da barragem " + barragem, conexao -> {
            if (idAberta(conexao, barragem).isPresent()) {
                throw new IllegalStateException("A barragem " + barragem + " já tem uma emergência aberta");
            }
            var agora = autoria.agora();
            long id;
            // a marcação de teste vem da barragem
            try (var comando = conexao.prepareStatement("""
                    INSERT INTO emergencia (barragem_id, nivel, descricao, medidas, notificacao_id, iniciada_em,
                        proxima_comunicacao_em, criado_em, criado_por, atualizado_em, atualizado_por, teste)
                    SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, teste FROM barragem WHERE id = ?
                    RETURNING id
                    """)) {
                comando.setString(1, barragem.valor());
                comando.setInt(2, nivel.numero());
                comando.setString(3, descricao);
                comando.setString(4, medidas);
                if (notificacao == null) {
                    comando.setNull(5, Types.INTEGER);
                } else {
                    comando.setLong(5, notificacao);
                }
                comando.setString(6, BancoDados.data(iniciadaEm));
                comando.setString(7, data(proximaComunicacaoEm));
                comando.setString(8, agora);
                comando.setLong(9, autoria.usuario());
                comando.setString(10, agora);
                comando.setLong(11, autoria.usuario());
                comando.setString(12, barragem.valor());
                try (var gerado = comando.executeQuery()) {
                    if (!gerado.next()) {
                        throw new IllegalArgumentException("Barragem não encontrada: " + barragem);
                    }
                    id = gerado.getLong(1);
                }
            }
            inserirDocumentos(conexao, id, iniciadaEm, documentos);
            return id;
        });
    }

    @Override
    public Optional<Emergencia> aberta(BarragemId barragem) {
        return umaEmergencia("buscar a emergência aberta da barragem " + barragem, """
                WHERE e.barragem_id = ? AND e.encerrada_em IS NULL AND e.excluido_em IS NULL
                """, comando -> comando.setString(1, barragem.valor()));
    }

    @Override
    public Optional<Emergencia> buscar(BarragemId barragem, long id) {
        return umaEmergencia("buscar a emergência " + id, """
                WHERE e.id = ? AND e.barragem_id = ? AND e.excluido_em IS NULL
                """, comando -> {
                    comando.setLong(1, id);
                    comando.setString(2, barragem.valor());
                });
    }

    @Override
    public List<Emergencia> listar(BarragemId barragem) {
        return jdbc.executar("listar as emergências da barragem " + barragem, conexao -> {
            try (var consulta = conexao.prepareStatement(SELECIONAR_EMERGENCIA + """
                    WHERE e.barragem_id = ? AND e.excluido_em IS NULL
                    ORDER BY e.iniciada_em DESC, e.id DESC
                    """)) {
                consulta.setString(1, barragem.valor());
                try (var linhas = consulta.executeQuery()) {
                    var emergencias = new ArrayList<Emergencia>();
                    while (linhas.next()) {
                        emergencias.add(emergencia(linhas));
                    }
                    return emergencias;
                }
            }
        });
    }

    @Override
    public void alterarNivel(long emergencia, NivelEmergencia nivel, String descricao, String medidas, Instant em,
            Instant proximaComunicacaoEm, List<NovoDocumento> documentos) {
        jdbc.emTransacao("mudar o nível da emergência " + emergencia, conexao -> {
            try (var comando = conexao.prepareStatement("""
                    UPDATE emergencia SET nivel = ?, descricao = ?, medidas = ?, proxima_comunicacao_em = ?,
                        atualizado_em = ?, atualizado_por = ?
                    WHERE id = ? AND encerrada_em IS NULL AND excluido_em IS NULL
                    """)) {
                comando.setInt(1, nivel.numero());
                comando.setString(2, descricao);
                comando.setString(3, medidas);
                comando.setString(4, data(proximaComunicacaoEm));
                comando.setString(5, autoria.agora());
                comando.setLong(6, autoria.usuario());
                comando.setLong(7, emergencia);
                exigirUmaLinha(comando, emergencia);
            }
            inserirDocumentos(conexao, emergencia, em, documentos);
            return null;
        });
    }

    @Override
    public void encerrar(long emergencia, Instant encerradaEm, String observacao, List<NovoDocumento> documentos) {
        jdbc.emTransacao("encerrar a emergência " + emergencia, conexao -> {
            try (var comando = conexao.prepareStatement("""
                    UPDATE emergencia SET encerrada_em = ?, encerrada_por = ?, observacao_encerramento = ?,
                        proxima_comunicacao_em = NULL, atualizado_em = ?, atualizado_por = ?
                    WHERE id = ? AND encerrada_em IS NULL AND excluido_em IS NULL
                    """)) {
                comando.setString(1, BancoDados.data(encerradaEm));
                comando.setLong(2, autoria.usuario());
                comando.setString(3, observacao);
                comando.setString(4, autoria.agora());
                comando.setLong(5, autoria.usuario());
                comando.setLong(6, emergencia);
                exigirUmaLinha(comando, emergencia);
            }
            inserirDocumentos(conexao, emergencia, encerradaEm, documentos);
            return null;
        });
    }

    @Override
    public List<DocumentoEmitido> documentos(long emergencia) {
        return jdbc.executar("buscar os documentos da emergência " + emergencia, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT d.id, d.tipo, d.nivel, d.emitido_em, coalesce(u.login, u.nome) AS emitido_por, d.texto
                    FROM emergencia_documento d JOIN usuario u ON u.id = d.criado_por
                    WHERE d.emergencia_id = ? AND d.excluido_em IS NULL
                    ORDER BY d.id
                    """)) {
                consulta.setLong(1, emergencia);
                try (var linhas = consulta.executeQuery()) {
                    var documentos = new ArrayList<DocumentoEmitido>();
                    while (linhas.next()) {
                        documentos.add(new DocumentoEmitido(
                                linhas.getLong("id"),
                                TipoDocumento.valueOf(linhas.getString("tipo")),
                                NivelEmergencia.de(linhas.getInt("nivel")),
                                Instant.parse(linhas.getString("emitido_em")),
                                linhas.getString("emitido_por"),
                                linhas.getString("texto")));
                    }
                    return documentos;
                }
            }
        });
    }

    @Override
    public long registrarAcionamento(long emergencia, ContatoBarragem contato, NivelEmergencia nivel, String meio,
            Instant acionadoEm, String observacao) {
        return jdbc.emTransacao("registrar o acionamento de " + contato.entidade(), conexao -> {
            var agora = autoria.agora();
            try (var comando = conexao.prepareStatement("""
                    INSERT INTO emergencia_acionamento (emergencia_id, contato, entidade, responsavel, papel, nivel,
                        meio, acionado_em, observacao, criado_em, criado_por, atualizado_em, atualizado_por, teste)
                    SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, teste FROM emergencia WHERE id = ?
                    RETURNING id
                    """)) {
                comando.setLong(1, emergencia);
                comando.setString(2, contato.chave());
                comando.setString(3, contato.entidade());
                comando.setString(4, contato.responsavel());
                comando.setString(5, contato.papel().name());
                comando.setInt(6, nivel.numero());
                comando.setString(7, meio);
                comando.setString(8, BancoDados.data(acionadoEm));
                comando.setString(9, observacao);
                comando.setString(10, agora);
                comando.setLong(11, autoria.usuario());
                comando.setString(12, agora);
                comando.setLong(13, autoria.usuario());
                comando.setLong(14, emergencia);
                try (var gerado = comando.executeQuery()) {
                    if (!gerado.next()) {
                        throw new IllegalArgumentException("Emergência não encontrada: " + emergencia);
                    }
                    return gerado.getLong(1);
                }
            }
        });
    }

    @Override
    public Optional<AcionamentoRegistrado> buscarAcionamento(BarragemId barragem, long id) {
        return jdbc.executar("buscar o acionamento " + id, conexao -> {
            try (var consulta = conexao.prepareStatement(SELECIONAR_ACIONAMENTO + """
                    WHERE a.id = ? AND e.barragem_id = ? AND a.excluido_em IS NULL AND e.excluido_em IS NULL
                    """)) {
                consulta.setLong(1, id);
                consulta.setString(2, barragem.valor());
                try (var linha = consulta.executeQuery()) {
                    return linha.next() ? Optional.of(acionamento(linha)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public boolean confirmar(long acionamento, Instant confirmadoEm, String quemConfirmou, String observacao) {
        return jdbc.executar("confirmar o acionamento " + acionamento, conexao -> {
            try (var comando = conexao.prepareStatement("""
                    UPDATE emergencia_acionamento SET confirmado_em = ?, confirmado_por = ?, quem_confirmou = ?,
                        observacao_confirmacao = ?, atualizado_em = ?, atualizado_por = ?
                    WHERE id = ? AND confirmado_em IS NULL AND excluido_em IS NULL
                    """)) {
                comando.setString(1, BancoDados.data(confirmadoEm));
                comando.setLong(2, autoria.usuario());
                comando.setString(3, quemConfirmou);
                comando.setString(4, observacao);
                comando.setString(5, autoria.agora());
                comando.setLong(6, autoria.usuario());
                comando.setLong(7, acionamento);
                return comando.executeUpdate() == 1;
            }
        });
    }

    @Override
    public List<AcionamentoRegistrado> acionamentos(long emergencia) {
        return jdbc.executar("buscar os acionamentos da emergência " + emergencia, conexao -> {
            try (var consulta = conexao.prepareStatement(SELECIONAR_ACIONAMENTO + """
                    WHERE a.emergencia_id = ? AND a.excluido_em IS NULL
                    ORDER BY a.acionado_em, a.id
                    """)) {
                consulta.setLong(1, emergencia);
                try (var linhas = consulta.executeQuery()) {
                    var acionamentos = new ArrayList<AcionamentoRegistrado>();
                    while (linhas.next()) {
                        acionamentos.add(acionamento(linhas));
                    }
                    return acionamentos;
                }
            }
        });
    }

    @FunctionalInterface
    private interface Parametros {
        void preencher(PreparedStatement comando) throws SQLException;
    }

    private Optional<Emergencia> umaEmergencia(String descricao, String filtro, Parametros parametros) {
        return jdbc.executar(descricao, conexao -> {
            try (var consulta = conexao.prepareStatement(SELECIONAR_EMERGENCIA + filtro)) {
                parametros.preencher(consulta);
                try (var linha = consulta.executeQuery()) {
                    return linha.next() ? Optional.of(emergencia(linha)) : Optional.empty();
                }
            }
        });
    }

    private static Optional<Long> idAberta(Connection conexao, BarragemId barragem) throws SQLException {
        try (var consulta = conexao.prepareStatement(
                "SELECT id FROM emergencia WHERE barragem_id = ? AND encerrada_em IS NULL AND excluido_em IS NULL")) {
            consulta.setString(1, barragem.valor());
            try (var linha = consulta.executeQuery()) {
                return linha.next() ? Optional.of(linha.getLong(1)) : Optional.empty();
            }
        }
    }

    private void inserirDocumentos(Connection conexao, long emergencia, Instant emitidoEm, List<NovoDocumento> documentos)
            throws SQLException {
        var agora = autoria.agora();
        try (var comando = conexao.prepareStatement("""
                INSERT INTO emergencia_documento (emergencia_id, tipo, nivel, emitido_em, texto,
                    criado_em, criado_por, atualizado_em, atualizado_por, teste)
                SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, teste FROM emergencia WHERE id = ?
                """)) {
            for (var documento : documentos) {
                comando.setLong(1, emergencia);
                comando.setString(2, documento.tipo().name());
                comando.setInt(3, documento.nivel().numero());
                comando.setString(4, BancoDados.data(emitidoEm));
                comando.setString(5, documento.texto());
                comando.setString(6, agora);
                comando.setLong(7, autoria.usuario());
                comando.setString(8, agora);
                comando.setLong(9, autoria.usuario());
                comando.setLong(10, emergencia);
                comando.addBatch();
            }
            comando.executeBatch();
        }
    }

    private static void exigirUmaLinha(PreparedStatement comando, long emergencia) throws SQLException {
        if (comando.executeUpdate() != 1) {
            throw new IllegalStateException("A emergência " + emergencia + " não está aberta");
        }
    }

    private static Emergencia emergencia(ResultSet linha) throws SQLException {
        var notificacao = linha.getObject("notificacao_id") == null ? null : linha.getLong("notificacao_id");
        return new Emergencia(
                linha.getLong("id"),
                new BarragemId(linha.getString("barragem_id")),
                NivelEmergencia.de(linha.getInt("nivel")),
                linha.getString("descricao"),
                linha.getString("medidas"),
                notificacao,
                Instant.parse(linha.getString("iniciada_em")),
                linha.getString("iniciada_por"),
                instante(linha.getString("proxima_comunicacao_em")),
                instante(linha.getString("encerrada_em")),
                linha.getString("encerrada_por"),
                linha.getString("observacao_encerramento"));
    }

    private static AcionamentoRegistrado acionamento(ResultSet linha) throws SQLException {
        return new AcionamentoRegistrado(
                linha.getLong("id"),
                linha.getLong("emergencia_id"),
                linha.getString("contato"),
                linha.getString("entidade"),
                linha.getString("responsavel"),
                PapelContato.valueOf(linha.getString("papel")),
                NivelEmergencia.de(linha.getInt("nivel")),
                linha.getString("meio"),
                Instant.parse(linha.getString("acionado_em")),
                linha.getString("acionado_por"),
                linha.getString("observacao"),
                instante(linha.getString("confirmado_em")),
                linha.getString("confirmado_por"),
                linha.getString("quem_confirmou"),
                linha.getString("observacao_confirmacao"));
    }

    private static String data(Instant instante) {
        return instante == null ? null : BancoDados.data(instante);
    }

    private static Instant instante(String texto) {
        return texto == null ? null : Instant.parse(texto);
    }
}
