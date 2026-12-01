package br.com.damiq.desktop.aplicacao.motor;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.configuracao.Configuracao;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pedido da operação {@code calcular}.
 *
 * @param calculo identificador do cálculo no catálogo (ex.: {@code percolacao.piping})
 * @param entradas valores digitados, pelo nome do campo; campos opcionais podem faltar
 * @param configuracao configuração vigente da barragem, de onde vêm os critérios ({@code limites_calculo});
 *     {@code null} = critérios padrão do motor
 * @param diretorioGraficos pasta onde o motor grava a imagem dos cálculos que têm gráfico; {@code null} = sem
 *     gráfico
 */
public record RequisicaoCalculo(
        String calculo, Map<String, ValorEntrada> entradas, Configuracao configuracao, Path diretorioGraficos) {

    public RequisicaoCalculo {
        calculo = Validacao.textoObrigatorio(calculo, "cálculo");
        entradas = Collections.unmodifiableMap(new LinkedHashMap<>(Validacao.obrigatorio(entradas, "entradas")));
    }
}
