package br.com.damiq.desktop.aplicacao.motor;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Resposta da operação {@code calcular}: resultados, memória de cálculo pronta para a tela e o laudo, e os
 * gráficos gerados.
 *
 * @param entradas valores usados, já convertidos para a unidade padrão de cada campo (inclui os padrões aplicados)
 * @param status o pior status entre os resultados
 * @param versaoConfiguracao versão da configuração cujos critérios foram aplicados; {@code null} = padrões do
 *     motor
 */
public record ResultadoCalculo(
        String calculo,
        String titulo,
        String fonte,
        Map<String, ValorEntrada> entradas,
        List<Item> resultados,
        Memoria memoria,
        Severidade status,
        List<Grafico> graficos,
        String versaoConfiguracao) {

    public ResultadoCalculo {
        calculo = Validacao.textoObrigatorio(calculo, "cálculo");
        titulo = Validacao.textoObrigatorio(titulo, "título do cálculo");
        fonte = Validacao.textoObrigatorio(fonte, "fonte do cálculo");
        entradas = Collections.unmodifiableMap(new LinkedHashMap<>(Validacao.obrigatorio(entradas, "entradas")));
        resultados = List.copyOf(Validacao.obrigatorio(resultados, "resultados"));
        Validacao.obrigatorio(memoria, "memória de cálculo");
        Validacao.obrigatorio(status, "status do cálculo");
        graficos = List.copyOf(Validacao.obrigatorio(graficos, "gráficos"));
    }

    /**
     * Um resultado do cálculo.
     *
     * @param id identificador do resultado (ex.: {@code percolacao.piping.fs})
     * @param valor {@code null} num resultado só categórico
     * @param status OK, AVISO, ALERTA (não atende ao critério) ou CRITICO (ex.: FS &lt; 1)
     * @param limite critério comparado (ex.: FS mínimo 1,5); {@code null} quando não há
     * @param rotulo texto de um resultado categórico (ex.: classe de risco "B"); {@code null} nos numéricos
     */
    public record Item(
            String id,
            String descricao,
            Double valor,
            String unidade,
            Severidade status,
            Double limite,
            List<String> premissas,
            String fonte,
            String rotulo) {

        public Item {
            id = Validacao.textoObrigatorio(id, "identificador do resultado");
            Validacao.obrigatorio(status, "status do resultado " + id);
            premissas = premissas == null ? List.of() : List.copyOf(premissas);
        }
    }

    /**
     * Memória de cálculo, em português e com vírgula decimal, pronta para exibir e para o laudo.
     *
     * @param premissas padrões e critérios aplicados, com a origem (ex.: "fs_min_piping = 1,5 (padrão do motor)")
     * @param conclusoes parecer nos cálculos com critério (ex.: "FS = 2,18 ≥ 1,5: atende ao critério ...")
     */
    public record Memoria(List<Passo> passos, List<String> premissas, List<String> conclusoes, List<Tabela> tabelas) {

        public Memoria {
            passos = passos == null ? List.of() : List.copyOf(passos);
            premissas = premissas == null ? List.of() : List.copyOf(premissas);
            conclusoes = conclusoes == null ? List.of() : List.copyOf(conclusoes);
            tabelas = tabelas == null ? List.of() : List.copyOf(tabelas);
        }
    }

    /** Um passo: a fórmula e a substituição com os valores (ex.: "Δh = 10 / 12 = 0,833333 m"). */
    public record Passo(String descricao, String formula, String substituicao, Double valor, String unidade) {}

    /**
     * Tabela de apoio (ex.: o cálculo fatia a fatia).
     *
     * @param linhas células como texto (números no formato do JSON, com ponto decimal)
     */
    public record Tabela(String titulo, List<Coluna> colunas, List<List<String>> linhas) {

        public Tabela {
            colunas = colunas == null ? List.of() : List.copyOf(colunas);
            linhas = linhas == null ? List.of() : linhas.stream().map(List::copyOf).toList();
        }
    }

    public record Coluna(String nome, String unidade) {}

    /** Imagem gerada pelo motor (ex.: {@code curva_cota_area_volume}). */
    public record Grafico(String tipo, Path arquivo) {

        public Grafico {
            tipo = Validacao.textoObrigatorio(tipo, "tipo do gráfico");
            Validacao.obrigatorio(arquivo, "arquivo do gráfico");
        }
    }
}
