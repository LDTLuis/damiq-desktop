package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Cálculos de engenharia executados em cada barragem. Registros excluídos ficam de fora das consultas. */
public interface RepositorioCalculos {

    /**
     * Grava o cálculo em nome do usuário corrente; a marcação de teste vem da barragem.
     *
     * @return identificador do cálculo
     */
    long registrar(BarragemId barragem, Instant executadoEm, Map<String, ValorEntrada> entradasInformadas,
            ResultadoCalculo resultado, String versaoMotor);

    /** Histórico da barragem, do mais recente ao mais antigo. */
    List<ResumoCalculo> listar(BarragemId barragem);

    /** O cálculo completo, se ele for dessa barragem. */
    Optional<CalculoRegistrado> buscar(BarragemId barragem, long id);
}
