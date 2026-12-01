package br.com.damiq.desktop.infraestrutura.persistencia;

import br.com.damiq.desktop.aplicacao.calculo.CalculoRegistrado;
import br.com.damiq.desktop.aplicacao.calculo.RepositorioCalculos;
import br.com.damiq.desktop.aplicacao.calculo.ResumoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.infraestrutura.motor.ContratoCalculo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * {@link RepositorioCalculos} na tabela {@code calculo}. As entradas e o resultado ficam em JSON, na forma do
 * contrato do motor ({@link ContratoCalculo}); quem executou é o {@code criado_por}.
 */
public final class RepositorioCalculosJdbc implements RepositorioCalculos {

    private final Jdbc jdbc;
    private final Autoria autoria;

    public RepositorioCalculosJdbc(DataSource fonte, Autoria autoria) {
        this.jdbc = new Jdbc(Validacao.obrigatorio(fonte, "banco de dados"));
        this.autoria = Validacao.obrigatorio(autoria, "autoria");
    }

    @Override
    public long registrar(BarragemId barragem, Instant executadoEm, Map<String, ValorEntrada> entradasInformadas,
            ResultadoCalculo resultado, String versaoMotor) {
        return jdbc.emTransacao("gravar o cálculo " + resultado.calculo() + " da barragem " + barragem, conexao -> {
            var agora = autoria.agora();
            // a marcação de teste vem da barragem
            try (var comando = conexao.prepareStatement("""
                    INSERT INTO calculo (barragem_id, calculo, titulo, status, entradas, resultado,
                        versao_configuracao, versao_motor, executado_em,
                        criado_em, criado_por, atualizado_em, atualizado_por, teste)
                    SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, teste FROM barragem WHERE id = ?
                    RETURNING id
                    """)) {
                comando.setString(1, barragem.valor());
                comando.setString(2, resultado.calculo());
                comando.setString(3, resultado.titulo());
                comando.setString(4, resultado.status().name());
                comando.setString(5, ContratoCalculo.entradas(entradasInformadas).toString());
                comando.setString(6, ContratoCalculo.json(resultado).toString());
                comando.setString(7, resultado.versaoConfiguracao());
                comando.setString(8, versaoMotor);
                comando.setString(9, BancoDados.data(executadoEm));
                comando.setString(10, agora);
                comando.setLong(11, autoria.usuario());
                comando.setString(12, agora);
                comando.setLong(13, autoria.usuario());
                comando.setString(14, barragem.valor());
                try (var gerado = comando.executeQuery()) {
                    if (!gerado.next()) {
                        throw new FalhaBancoDadosException("Barragem não encontrada ao gravar o cálculo: " + barragem, null);
                    }
                    return gerado.getLong(1);
                }
            }
        });
    }

    @Override
    public List<ResumoCalculo> listar(BarragemId barragem) {
        return jdbc.executar("listar os cálculos da barragem " + barragem, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT c.id, c.calculo, c.titulo, c.executado_em, u.login, u.nome, c.status,
                           json_array_length(c.resultado, '$.graficos') AS graficos
                    FROM calculo c JOIN usuario u ON u.id = c.criado_por
                    WHERE c.barragem_id = ? AND c.excluido_em IS NULL
                    ORDER BY c.executado_em DESC, c.id DESC
                    """)) {
                consulta.setString(1, barragem.valor());
                try (var linhas = consulta.executeQuery()) {
                    var calculos = new ArrayList<ResumoCalculo>();
                    while (linhas.next()) {
                        calculos.add(new ResumoCalculo(
                                linhas.getLong("id"),
                                linhas.getString("calculo"),
                                linhas.getString("titulo"),
                                Instant.parse(linhas.getString("executado_em")),
                                autor(linhas.getString("login"), linhas.getString("nome")),
                                Severidade.valueOf(linhas.getString("status")),
                                linhas.getInt("graficos") > 0));
                    }
                    return calculos;
                }
            }
        });
    }

    @Override
    public Optional<CalculoRegistrado> buscar(BarragemId barragem, long id) {
        return jdbc.executar("buscar o cálculo " + id, conexao -> {
            try (var consulta = conexao.prepareStatement("""
                    SELECT c.executado_em, u.login, u.nome, c.entradas, c.resultado, c.versao_motor
                    FROM calculo c JOIN usuario u ON u.id = c.criado_por
                    WHERE c.id = ? AND c.barragem_id = ? AND c.excluido_em IS NULL
                    """)) {
                consulta.setLong(1, id);
                consulta.setString(2, barragem.valor());
                try (var linha = consulta.executeQuery()) {
                    if (!linha.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new CalculoRegistrado(
                            id,
                            barragem,
                            Instant.parse(linha.getString("executado_em")),
                            autor(linha.getString("login"), linha.getString("nome")),
                            ContratoCalculo.entradas(ContratoCalculo.JSON.readTree(linha.getString("entradas"))),
                            ContratoCalculo.resultado(ContratoCalculo.JSON.readTree(linha.getString("resultado"))),
                            linha.getString("versao_motor")));
                }
            }
        });
    }

    /** Login de quem executou; o usuário "sistema" (sem login) aparece pelo nome. */
    private static String autor(String login, String nome) {
        return login != null ? login : nome;
    }
}
