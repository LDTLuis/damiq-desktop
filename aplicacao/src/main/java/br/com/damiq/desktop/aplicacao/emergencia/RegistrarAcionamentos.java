package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registra, numa emergência do PAE, que um contato foi acionado (quando e por qual meio) e, depois, a confirmação de
 * recebimento (art. 28: registros das atividades). O Desktop não envia nada sozinho: o acionamento é feito por
 * telefone, e-mail etc. e só registrado aqui.
 *
 * <p>Exige {@link Permissao#REGISTRAR_ACIONAMENTOS} na barragem (padrão dos três perfis).
 */
public final class RegistrarAcionamentos {

    private static final Logger LOG = LoggerFactory.getLogger(RegistrarAcionamentos.class);

    private final RepositorioEmergencias emergencias;
    private final RepositorioBarragens barragens;
    private final ControleAcesso controle;
    private final Clock relogio;

    public RegistrarAcionamentos(RepositorioEmergencias emergencias, RepositorioBarragens barragens,
            ControleAcesso controle, Clock relogio) {
        this.emergencias = Validacao.obrigatorio(emergencias, "repositório de emergências");
        this.barragens = Validacao.obrigatorio(barragens, "repositório de barragens");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
    }

    /**
     * Registra que o contato foi acionado na emergência aberta da barragem. O mesmo contato pode ser acionado mais de
     * uma vez (ex.: não atendeu e foi tentado de novo).
     *
     * @param contato chave do contato no cadastro da barragem (titular ou substituto)
     * @param meio como foi acionado (ex.: "telefone 199"); opcional
     * @throws AcessoNegadoException se o usuário conectado não puder registrar acionamentos nessa barragem
     * @throws IllegalStateException se não houver emergência aberta
     * @throws IllegalArgumentException se o contato não estiver no cadastro da barragem
     */
    public AcionamentoRegistrado acionar(BarragemId barragem, String contato, String meio, String observacao) {
        var usuario = controle.exigir(Permissao.REGISTRAR_ACIONAMENTOS, Validacao.obrigatorio(barragem, "barragem"));
        var aberta = emergencias.aberta(barragem)
                .orElseThrow(() -> new IllegalStateException("A barragem não tem emergência aberta"));
        var chave = Validacao.textoObrigatorio(contato, "contato");
        var cadastrado = barragens.buscarCadastro(barragem).stream()
                .flatMap(c -> c.contatos().stream())
                .filter(c -> c.chave().equals(chave))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Contato não encontrado no cadastro da barragem: " + chave));

        var id = emergencias.registrarAcionamento(
                aberta.id(), cadastrado, aberta.nivel(), texto(meio), relogio.instant(), texto(observacao));
        LOG.info("Emergência {}: {} acionado por {}{}", aberta.id(), cadastrado.entidade(), usuario.login(),
                meio == null ? "" : " (" + meio + ")");
        return emergencias.buscarAcionamento(barragem, id).orElseThrow();
    }

    /**
     * Registra a confirmação de recebimento de um acionamento (também depois do encerramento da emergência).
     *
     * @param quemConfirmou nome de quem, do lado do contato, confirmou; opcional
     * @throws AcessoNegadoException se o usuário conectado não puder registrar acionamentos nessa barragem
     * @throws IllegalArgumentException se o acionamento não existir nessa barragem
     * @throws IllegalStateException se o recebimento já tiver sido confirmado
     */
    public AcionamentoRegistrado confirmarRecebimento(
            BarragemId barragem, long acionamento, String quemConfirmou, String observacao) {
        var usuario = controle.exigir(Permissao.REGISTRAR_ACIONAMENTOS, Validacao.obrigatorio(barragem, "barragem"));
        var registrado = emergencias.buscarAcionamento(barragem, acionamento)
                .orElseThrow(() -> new IllegalArgumentException("Acionamento não encontrado: " + acionamento));
        if (!emergencias.confirmar(acionamento, relogio.instant(), texto(quemConfirmou), texto(observacao))) {
            throw new IllegalStateException("O recebimento de " + registrado.entidade() + " já foi confirmado");
        }
        LOG.info("Emergência {}: recebimento de {} confirmado, registrado por {}", registrado.emergencia(),
                registrado.entidade(), usuario.login());
        return emergencias.buscarAcionamento(barragem, acionamento).orElseThrow();
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }
}
