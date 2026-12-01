package br.com.damiq.desktop.aplicacao.motor;

import br.com.damiq.desktop.dominio.Validacao;
import java.util.List;

/**
 * Um cálculo de engenharia do catálogo do motor ({@code listar_calculos}): o que ele calcula, de onde vem a fórmula
 * e os campos que a tela deve pedir.
 *
 * @param id identificador para {@code calcular} (ex.: {@code percolacao.piping})
 * @param modulo grupo do cálculo (ex.: {@code percolacao}, {@code hidrologia})
 * @param fonte de onde vem a fórmula (ex.: nota da apostila)
 * @param limites critérios de aceitação que o cálculo usa, configuráveis na Central ({@code limites_calculo})
 */
public record DescricaoCalculo(
        String id, String modulo, String titulo, String fonte, List<Campo> entradas, List<Limite> limites) {

    public DescricaoCalculo {
        id = Validacao.textoObrigatorio(id, "identificador do cálculo");
        modulo = Validacao.textoObrigatorio(modulo, "módulo do cálculo " + id);
        titulo = Validacao.textoObrigatorio(titulo, "título do cálculo " + id);
        fonte = Validacao.textoObrigatorio(fonte, "fonte do cálculo " + id);
        entradas = List.copyOf(Validacao.obrigatorio(entradas, "entradas do cálculo " + id));
        limites = List.copyOf(Validacao.obrigatorio(limites, "limites do cálculo " + id));
    }

    /** Tipo de um campo de entrada: um número, ou uma tabela de linhas com colunas numéricas. */
    public enum TipoCampo {
        NUMERO,
        TABELA
    }

    /**
     * Campo que a tela coleta. Num campo numérico, rótulo = {@code descricao} e a lista de unidades =
     * {@code unidadesAceitas}. Numa tabela, cada coluna é um {@code Campo} numérico em {@code colunas}.
     *
     * @param unidade unidade padrão do valor (quando o usuário não escolhe outra); {@code null} na tabela
     * @param padrao valor usado quando o campo opcional fica vazio; {@code null} se não houver
     * @param minimo menor valor aceito ({@code minimoInclusivo}: se ele próprio vale); {@code null} se livre
     * @param maximo maior valor aceito ({@code maximoInclusivo}: se ele próprio vale); {@code null} se livre
     * @param minLinhas número mínimo de linhas de uma tabela; {@code null} num campo numérico
     */
    public record Campo(
            String nome,
            TipoCampo tipo,
            String descricao,
            String unidade,
            List<String> unidadesAceitas,
            boolean obrigatoria,
            Double padrao,
            Double minimo,
            boolean minimoInclusivo,
            Double maximo,
            boolean maximoInclusivo,
            boolean inteiro,
            Integer minLinhas,
            List<Campo> colunas) {

        public Campo {
            nome = Validacao.textoObrigatorio(nome, "nome do campo");
            Validacao.obrigatorio(tipo, "tipo do campo " + nome);
            unidadesAceitas = unidadesAceitas == null ? List.of() : List.copyOf(unidadesAceitas);
            colunas = colunas == null ? List.of() : List.copyOf(colunas);
        }
    }

    /** Critério de aceitação do cálculo (ex.: {@code fs_min_piping}, padrão 1,5). */
    public record Limite(String nome, String descricao, double padrao) {

        public Limite {
            nome = Validacao.textoObrigatorio(nome, "nome do limite");
        }
    }
}
