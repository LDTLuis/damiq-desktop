package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.medicao.Lacuna;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import java.util.List;
import java.util.Optional;

/** Consultas ao que já foi processado, para o dashboard. Registros excluídos ficam de fora. */
public interface RepositorioMonitoramento {

    /** O processamento mais recente da barragem. */
    Optional<UltimoProcessamento> ultimoProcessamento(BarragemId barragem);

    /** Episódios de alerta que terminam na última leitura do respectivo instrumento: os que estão em andamento. */
    List<Alerta> alertasEmAndamento(BarragemId barragem);

    /** Tipo de grandeza do instrumento, pelas leituras gravadas; vazio se ele não tiver nenhuma. */
    Optional<TipoMedicao> tipo(BarragemId barragem, CodigoInstrumento instrumento);

    /** Leituras do instrumento no período, da mais antiga à mais nova. */
    List<PontoSerie> pontos(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo);

    /** Lacunas do instrumento que se sobrepõem ao período, da mais antiga à mais nova. */
    List<Lacuna> lacunas(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo);

    /**
     * Episódios de alerta que se sobrepõem ao período, do mais antigo ao mais novo.
     *
     * @param instrumento {@code null} para todos os instrumentos da barragem
     */
    List<Alerta> alertas(BarragemId barragem, CodigoInstrumento instrumento, Periodo periodo);
}
