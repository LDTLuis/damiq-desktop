package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cálculo de engenharia gravado na barragem: quem executou, quando, o que digitou e o que o motor devolveu.
 *
 * @param executadoPor login de quem executou
 * @param entradasInformadas valores como foram digitados (as convertidas estão em {@code resultado.entradas()})
 * @param versaoMotor versão do motor que fez a conta
 */
public record CalculoRegistrado(
        long id,
        BarragemId barragem,
        Instant executadoEm,
        String executadoPor,
        Map<String, ValorEntrada> entradasInformadas,
        ResultadoCalculo resultado,
        String versaoMotor) {

    public CalculoRegistrado {
        Validacao.obrigatorio(barragem, "barragem");
        Validacao.obrigatorio(executadoEm, "momento do cálculo");
        executadoPor = Validacao.textoObrigatorio(executadoPor, "quem executou o cálculo");
        entradasInformadas = Collections.unmodifiableMap(
                new LinkedHashMap<>(Validacao.obrigatorio(entradasInformadas, "entradas informadas")));
        Validacao.obrigatorio(resultado, "resultado do cálculo");
        versaoMotor = Validacao.textoObrigatorio(versaoMotor, "versão do motor");
    }
}
