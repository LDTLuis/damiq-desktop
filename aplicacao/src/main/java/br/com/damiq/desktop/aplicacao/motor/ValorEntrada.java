package br.com.damiq.desktop.aplicacao.motor;

import br.com.damiq.desktop.dominio.Validacao;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Valor digitado num campo de cálculo: um número (com unidade opcional) ou uma tabela de linhas. */
public sealed interface ValorEntrada {

    /**
     * Número; o motor confere se está dentro dos limites do campo.
     *
     * @param unidade uma das {@code unidadesAceitas} do campo; {@code null} = a unidade padrão do campo
     */
    record Numero(double valor, String unidade) implements ValorEntrada {

        public Numero {
            Validacao.finito(valor, "valor");
            unidade = unidade == null || unidade.isBlank() ? null : unidade.strip();
        }

        public static Numero de(double valor) {
            return new Numero(valor, null);
        }
    }

    /** Tabela: cada linha associa o nome da coluna ao número digitado. */
    record Tabela(List<Map<String, Numero>> linhas) implements ValorEntrada {

        public Tabela {
            linhas = Validacao.obrigatorio(linhas, "linhas da tabela").stream()
                    .map(linha -> java.util.Collections.unmodifiableMap(new LinkedHashMap<>(linha)))
                    .toList();
        }
    }
}
