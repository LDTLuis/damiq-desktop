package br.com.damiq.desktop.infraestrutura.persistencia;

import br.com.damiq.desktop.aplicacao.medicao.OrigemLeituras;
import br.com.damiq.desktop.aplicacao.monitoramento.Periodo;
import br.com.damiq.desktop.aplicacao.monitoramento.PontoSerie;
import br.com.damiq.desktop.aplicacao.monitoramento.RepositorioMonitoramento;
import br.com.damiq.desktop.aplicacao.monitoramento.UltimoProcessamento;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.medicao.Lacuna;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * {@link RepositorioMonitoramento} sobre as tabelas do processamento. As datas são texto ISO-8601 UTC no mesmo
 * formato, por isso as comparações de período são feitas no próprio texto; o fuso original volta da coluna
 * {@code fuso}.
 */
public final class RepositorioMonitoramentoJdbc implements RepositorioMonitoramento {

    private static final String COLUNAS_ALERTA = """
            SELECT a.instrumento, a.tipo, a.categoria, a.severidade, a.inicio, a.fim, a.fuso, a.leituras,
                   a.valor_extremo, a.unidade, a.limite, a.direcao, a.leitura_suspeita, a.mensagem, c.versao
            FROM alerta a
            JOIN processamento p ON p.id = a.processamento_id
            JOIN configuracao c ON c.id = p.configuracao_id
            """;

    private final Jdbc jdbc;

    public RepositorioMonitoramentoJdbc(DataSource fonte) {
        this.jdbc = new Jdbc(Validacao.obrigatorio(fonte, "banco de dados"));
    }

    @Override
    public Optional<UltimoProcessamento> ultimoProcessamento(BarragemId barragem) {
        return jdbc.executar("buscar o último processamento da barragem " + barragem, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT criado_em, origem, arquivo, status_barragem, status_dados, nivel_resposta
                    FROM processamento WHERE barragem_id = ? AND excluido_em IS NULL
                    ORDER BY criado_em DESC, id DESC LIMIT 1
                    """)) {
                consulta.setString(1, barragem.valor());
                try (var linhas = consulta.executeQuery()) {
                    if (!linhas.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new UltimoProcessamento(
                            Instant.parse(linhas.getString("criado_em")),
                            OrigemLeituras.valueOf(linhas.getString("origem")),
                            linhas.getString("arquivo"),
                            Severidade.valueOf(linhas.getString("status_barragem")),
                            Severidade.valueOf(linhas.getString("status_dados")),
                            linhas.getInt("nivel_resposta")));
                }
            }
        });
    }

    @Override
    public List<Alerta> alertasEmAndamento(BarragemId barragem) {
        return jdbc.executar("buscar os alertas em andamento da barragem " + barragem, conexao -> {
            try (var consulta = conexao.prepareStatement(COLUNAS_ALERTA + """
                    WHERE a.barragem_id = ? AND a.excluido_em IS NULL
                      AND a.fim = (SELECT max(m.momento) FROM medicao m
                                   WHERE m.barragem_id = a.barragem_id AND m.instrumento = a.instrumento
                                     AND m.excluido_em IS NULL)
                    ORDER BY a.instrumento, a.inicio
                    """)) {
                consulta.setString(1, barragem.valor());
                return alertas(consulta);
            }
        });
    }

    @Override
    public Optional<TipoMedicao> tipo(BarragemId barragem, CodigoInstrumento instrumento) {
        return jdbc.executar("buscar o tipo do instrumento " + instrumento, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT tipo FROM medicao
                    WHERE barragem_id = ? AND instrumento = ? AND excluido_em IS NULL
                    ORDER BY momento DESC LIMIT 1
                    """)) {
                consulta.setString(1, barragem.valor());
                consulta.setString(2, instrumento.valor());
                try (var linhas = consulta.executeQuery()) {
                    return linhas.next() ? Optional.of(TipoMedicao.valueOf(linhas.getString("tipo"))) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<PontoSerie> pontos(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo) {
        return jdbc.executar("buscar as leituras do instrumento " + instrumento, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT momento, fuso, valor, flags FROM medicao
                    WHERE barragem_id = ? AND instrumento = ? AND momento BETWEEN ? AND ? AND excluido_em IS NULL
                    ORDER BY momento
                    """)) {
                preencher(consulta, barragem, instrumento, periodo);
                try (var linhas = consulta.executeQuery()) {
                    var pontos = new ArrayList<PontoSerie>();
                    while (linhas.next()) {
                        pontos.add(new PontoSerie(
                                momento(linhas.getString("momento"), linhas.getString("fuso")),
                                linhas.getDouble("valor"),
                                flags(linhas.getString("flags"))));
                    }
                    return pontos;
                }
            }
        });
    }

    @Override
    public List<Lacuna> lacunas(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo) {
        return jdbc.executar("buscar as lacunas do instrumento " + instrumento, conexao -> {
            // sobrepõe o período: começa antes do fim dele e termina depois do início
            try (var consulta = conexao.prepareStatement("""
                    SELECT inicio, fim, fuso, duracao_s FROM lacuna
                    WHERE barragem_id = ? AND instrumento = ? AND fim >= ? AND inicio <= ? AND excluido_em IS NULL
                    ORDER BY inicio
                    """)) {
                preencher(consulta, barragem, instrumento, periodo);
                try (var linhas = consulta.executeQuery()) {
                    var lacunas = new ArrayList<Lacuna>();
                    while (linhas.next()) {
                        var fuso = linhas.getString("fuso");
                        lacunas.add(new Lacuna(
                                instrumento,
                                momento(linhas.getString("inicio"), fuso),
                                momento(linhas.getString("fim"), fuso),
                                Duration.ofSeconds(linhas.getLong("duracao_s"))));
                    }
                    return lacunas;
                }
            }
        });
    }

    @Override
    public List<Alerta> alertas(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo) {
        return jdbc.executar("buscar os alertas da barragem " + barragem, conexao -> {
            try (var consulta = conexao.prepareStatement(COLUNAS_ALERTA + """
                    WHERE a.barragem_id = ? AND (? IS NULL OR a.instrumento = ?)
                      AND a.fim >= ? AND a.inicio <= ? AND a.excluido_em IS NULL
                    ORDER BY a.inicio, a.instrumento
                    """)) {
                var codigo = instrumento == null ? null : instrumento.valor();
                consulta.setString(1, barragem.valor());
                consulta.setString(2, codigo);
                consulta.setString(3, codigo);
                consulta.setString(4, BancoDados.data(periodo.inicio()));
                consulta.setString(5, BancoDados.data(periodo.fim()));
                return alertas(consulta);
            }
        });
    }

    private static void preencher(
            PreparedStatement consulta, BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo)
            throws SQLException {
        consulta.setString(1, barragem.valor());
        consulta.setString(2, instrumento.valor());
        consulta.setString(3, BancoDados.data(periodo.inicio()));
        consulta.setString(4, BancoDados.data(periodo.fim()));
    }

    private static List<Alerta> alertas(PreparedStatement consulta) throws SQLException {
        try (ResultSet linhas = consulta.executeQuery()) {
            var alertas = new ArrayList<Alerta>();
            while (linhas.next()) {
                alertas.add(RepositorioNotificacoesJdbc.alerta(linhas));
            }
            return alertas;
        }
    }

    private static OffsetDateTime momento(String utc, String fuso) {
        return Instant.parse(utc).atOffset(ZoneOffset.of(fuso));
    }

    private static List<String> flags(String texto) {
        return texto == null || texto.isBlank() ? List.of() : Arrays.asList(texto.split(","));
    }
}
