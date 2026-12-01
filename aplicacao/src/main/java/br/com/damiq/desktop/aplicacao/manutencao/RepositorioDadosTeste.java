package br.com.damiq.desktop.aplicacao.manutencao;

import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.util.Map;

/** Apaga fisicamente os registros marcados como teste ({@code teste = 1}) de uma barragem. */
public interface RepositorioDadosTeste {

    /**
     * Apaga, numa única transação, os dados de teste gerados neste aparelho para a barragem: processamentos,
     * leituras, rejeições, lacunas, alertas, notificações, cálculos de engenharia e emergências do PAE. Cadastro, configuração e
     * usuários ficam.
     *
     * @return quantos registros foram apagados em cada tabela, na ordem em que foram apagados
     */
    Map<String, Integer> apagarDadosDeTeste(BarragemId barragem);
}
