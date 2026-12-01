package br.com.damiq.desktop.aplicacao.motor;

import java.util.List;
import java.util.stream.Collectors;

/**
 * O motor recusou as entradas de um cálculo (código de saída 1): um erro por campo, para a tela destacar cada um
 * (ex.: {@code FORA_DO_INTERVALO} em {@code largura_base}; numa tabela, {@code fatias[2].alfa}). Também cobre o
 * cálculo inexistente ({@code CALCULO_DESCONHECIDO}, sem campo). Não é falha do motor: nada é gravado.
 */
public class EntradasInvalidasException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<MensagemMotor> erros;

    public EntradasInvalidasException(String calculo, List<MensagemMotor> erros) {
        super("Entradas recusadas no cálculo " + calculo + ": "
                + erros.stream().map(MensagemMotor::toString).collect(Collectors.joining("; ")));
        this.erros = List.copyOf(erros);
    }

    public List<MensagemMotor> erros() {
        return erros;
    }
}
