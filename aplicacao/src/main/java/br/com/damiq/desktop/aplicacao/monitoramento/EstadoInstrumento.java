package br.com.damiq.desktop.aplicacao.monitoramento;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.instrumento.Instrumento;
import br.com.damiq.desktop.dominio.medicao.Medicao;

/**
 * Como está um instrumento agora, para o cartão do dashboard.
 *
 * @param severidadeAtual o alerta mais grave em andamento ({@link Severidade#OK} se nenhum): um episódio está
 *     em andamento quando termina na última leitura do instrumento
 * @param leituraSuspeita algum desses alertas tem leitura fora da faixa plausível: verificar o instrumento
 * @param notificacaoAberta a notificação aberta mais grave do instrumento ({@link Severidade#OK} se nenhuma),
 *     que continua até alguém reconhecê-la, mesmo que a leitura já tenha voltado ao normal
 */
public record EstadoInstrumento(
        Instrumento instrumento,
        Medicao ultimaLeitura,
        Severidade severidadeAtual,
        boolean leituraSuspeita,
        Severidade notificacaoAberta) {

    public EstadoInstrumento {
        Validacao.obrigatorio(instrumento, "instrumento");
        Validacao.obrigatorio(ultimaLeitura, "última leitura");
        Validacao.obrigatorio(severidadeAtual, "severidade atual");
        Validacao.obrigatorio(notificacaoAberta, "notificação aberta");
    }
}
