package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.aplicacao.barragem.BarragemNaoCadastradaException;
import br.com.damiq.desktop.aplicacao.barragem.RepositorioBarragens;
import br.com.damiq.desktop.aplicacao.emergencia.RepositorioEmergencias.NovoDocumento;
import br.com.damiq.desktop.aplicacao.notificacao.ConsultarAcionamento;
import br.com.damiq.desktop.aplicacao.notificacao.RepositorioNotificacoes;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.CadastroBarragem;
import br.com.damiq.desktop.dominio.emergencia.DocumentosPae;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Declara, muda o nível e encerra a emergência do PAE da barragem (RF-06/RF-08, PAE cap. 11), emitindo os
 * formulários: mensagem de notificação a cada declaração ou mudança de nível; declarações de início e de
 * encerramento quando a emergência chega aos níveis 2 ou 3, onde o PAE as exige. Os textos saem em nome do usuário
 * conectado e ficam gravados como foram emitidos.
 *
 * <p>Exige {@link Permissao#GERIR_EMERGENCIA} na barragem (padrão do engenheiro e do administrador).
 */
public final class GerirEmergencia {

    private static final Logger LOG = LoggerFactory.getLogger(GerirEmergencia.class);

    private final RepositorioEmergencias emergencias;
    private final RepositorioBarragens barragens;
    private final RepositorioNotificacoes notificacoes;
    private final ConsultarAcionamento acionamento;
    private final ConsultarEmergencias consultar;
    private final ControleAcesso controle;
    private final Clock relogio;
    private final ZoneId fuso;

    /** @param fuso fuso das datas e horas escritas nos formulários */
    public GerirEmergencia(RepositorioEmergencias emergencias, RepositorioBarragens barragens,
            RepositorioNotificacoes notificacoes, ConsultarAcionamento acionamento, ConsultarEmergencias consultar,
            ControleAcesso controle, Clock relogio, ZoneId fuso) {
        this.emergencias = Validacao.obrigatorio(emergencias, "repositório de emergências");
        this.barragens = Validacao.obrigatorio(barragens, "repositório de barragens");
        this.notificacoes = Validacao.obrigatorio(notificacoes, "repositório de notificações");
        this.acionamento = Validacao.obrigatorio(acionamento, "consulta de acionamento");
        this.consultar = Validacao.obrigatorio(consultar, "consulta de emergências");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
        this.fuso = Validacao.obrigatorio(fuso, "fuso");
    }

    /**
     * Declara a emergência e emite os formulários do nível.
     *
     * @param nivel 1 (verde), 2 (amarelo) ou 3 (vermelho)
     * @param descricao situação e causa (vai para a declaração e para a mensagem)
     * @param medidas medidas adotadas; vazio = o texto padrão do PAE
     * @param notificacao notificação que motivou a declaração; {@code null} se não houver
     * @param horasProximaComunicacao prazo prometido para a próxima comunicação; {@code null} = sem prazo
     * @throws AcessoNegadoException se o usuário conectado não puder gerir emergências nessa barragem
     * @throws BarragemNaoCadastradaException se a barragem não tiver cadastro sincronizado (os formulários usam ele)
     * @throws IllegalStateException se a barragem já tiver uma emergência aberta
     * @throws IllegalArgumentException se o nível, a notificação ou o prazo forem inválidos
     */
    public EmergenciaCompleta declarar(BarragemId barragem, int nivel, String descricao, String medidas,
            Long notificacao, Integer horasProximaComunicacao) {
        var usuario = controle.exigir(Permissao.GERIR_EMERGENCIA, Validacao.obrigatorio(barragem, "barragem"));
        var cadastro = cadastro(barragem);
        var nivelEmergencia = NivelEmergencia.de(nivel);
        var situacao = Validacao.textoObrigatorio(descricao, "descrição da situação");
        conferirNotificacao(barragem, notificacao);
        emergencias.aberta(barragem).ifPresent(aberta -> {
            throw new IllegalStateException("A barragem já tem uma emergência aberta (" + aberta.nivel().rotulo()
                    + ", desde " + aberta.iniciadaEm() + "): mude o nível dela ou encerre-a antes");
        });

        var agora = relogio.instant();
        var documentos = new ArrayList<NovoDocumento>();
        if (nivelEmergencia.exigeDeclaracao()) {
            documentos.add(declaracaoInicio(cadastro, usuario, nivelEmergencia, agora, situacao));
        }
        documentos.add(mensagem(cadastro, usuario, nivelEmergencia, agora, false, situacao, medidas,
                horasProximaComunicacao));
        var id = emergencias.abrir(barragem, nivelEmergencia, situacao, texto(medidas), notificacao, agora,
                prazo(agora, horasProximaComunicacao), documentos);
        LOG.warn("Emergência {} declarada na barragem {} ({}) por {}", id, barragem, nivelEmergencia.rotulo(),
                usuario.login());
        return consultar.buscar(barragem, id);
    }

    /**
     * Muda o nível da emergência aberta e emite a mensagem de alteração. Ao chegar ao nível 2 ou 3 pela primeira vez,
     * emite também a declaração de início.
     *
     * @param descricao situação atualizada (vai para a mensagem)
     * @throws AcessoNegadoException se o usuário conectado não puder gerir emergências nessa barragem
     * @throws IllegalStateException se não houver emergência aberta
     * @throws IllegalArgumentException se o nível for inválido ou igual ao atual
     */
    public EmergenciaCompleta alterarNivel(BarragemId barragem, int nivel, String descricao, String medidas,
            Integer horasProximaComunicacao) {
        var usuario = controle.exigir(Permissao.GERIR_EMERGENCIA, Validacao.obrigatorio(barragem, "barragem"));
        var aberta = aberta(barragem);
        var novo = NivelEmergencia.de(nivel);
        if (novo == aberta.nivel()) {
            throw new IllegalArgumentException("A emergência já está no " + novo.rotulo());
        }
        var situacao = Validacao.textoObrigatorio(descricao, "descrição da situação");
        var cadastro = cadastro(barragem);

        var agora = relogio.instant();
        var documentos = new ArrayList<NovoDocumento>();
        if (novo.exigeDeclaracao() && !declarada(aberta)) {
            documentos.add(declaracaoInicio(cadastro, usuario, novo, agora, situacao));
        }
        documentos.add(mensagem(cadastro, usuario, novo, agora, true, situacao, medidas, horasProximaComunicacao));
        emergencias.alterarNivel(aberta.id(), novo, situacao, texto(medidas), agora,
                prazo(agora, horasProximaComunicacao), documentos);
        LOG.warn("Emergência {} da barragem {}: {} para {}, por {}", aberta.id(), barragem, aberta.nivel().rotulo(),
                novo.rotulo(), usuario.login());
        return consultar.buscar(barragem, aberta.id());
    }

    /**
     * Encerra a emergência aberta. Se ela chegou ao nível 2 ou 3, emite a declaração de encerramento.
     *
     * @param observacao opcional (vai para a declaração)
     * @throws AcessoNegadoException se o usuário conectado não puder gerir emergências nessa barragem
     * @throws IllegalStateException se não houver emergência aberta
     */
    public EmergenciaCompleta encerrar(BarragemId barragem, String observacao) {
        var usuario = controle.exigir(Permissao.GERIR_EMERGENCIA, Validacao.obrigatorio(barragem, "barragem"));
        var aberta = aberta(barragem);
        var agora = relogio.instant();
        var documentos = new ArrayList<NovoDocumento>();
        if (declarada(aberta)) {
            var texto = DocumentosPae.declaracaoEncerramento(dados(cadastro(barragem)), emissor(usuario),
                    aberta.nivel(), agora.atZone(fuso), observacao);
            documentos.add(new NovoDocumento(TipoDocumento.DECLARACAO_ENCERRAMENTO, aberta.nivel(), texto));
        }
        emergencias.encerrar(aberta.id(), agora, texto(observacao), documentos);
        LOG.warn("Emergência {} da barragem {} encerrada por {}", aberta.id(), barragem, usuario.login());
        return consultar.buscar(barragem, aberta.id());
    }

    private Emergencia aberta(BarragemId barragem) {
        return emergencias.aberta(barragem)
                .orElseThrow(() -> new IllegalStateException("A barragem não tem emergência aberta"));
    }

    private boolean declarada(Emergencia emergencia) {
        return emergencias.documentos(emergencia.id()).stream()
                .anyMatch(d -> d.tipo() == TipoDocumento.DECLARACAO_INICIO);
    }

    private CadastroBarragem cadastro(BarragemId barragem) {
        return barragens.buscarCadastro(barragem).orElseThrow(() -> new BarragemNaoCadastradaException(barragem));
    }

    private void conferirNotificacao(BarragemId barragem, Long notificacao) {
        if (notificacao == null) {
            return;
        }
        var encontrada = notificacoes.buscar(notificacao)
                .filter(n -> n.barragem().equals(barragem))
                .orElseThrow(() -> new IllegalArgumentException("Notificação não encontrada: " + notificacao));
        LOG.debug("Emergência motivada pela notificação {} ({})", encontrada.id(), encontrada.tipoAlerta());
    }

    private NovoDocumento declaracaoInicio(
            CadastroBarragem cadastro, Usuario usuario, NivelEmergencia nivel, Instant agora, String causa) {
        var texto = DocumentosPae.declaracaoInicio(dados(cadastro), emissor(usuario), nivel, agora.atZone(fuso), causa);
        return new NovoDocumento(TipoDocumento.DECLARACAO_INICIO, nivel, texto);
    }

    private NovoDocumento mensagem(CadastroBarragem cadastro, Usuario usuario, NivelEmergencia nivel, Instant agora,
            boolean alteracao, String situacao, String medidas, Integer horas) {
        var destinatarios = acionamento.para(cadastro.id(), nivel.numero()).contatos().stream()
                .map(c -> c.titular().responsavel() == null ? c.titular().entidade()
                        : c.titular().entidade() + " (" + c.titular().responsavel() + ")")
                .toList();
        var texto = DocumentosPae.mensagemNotificacao(dados(cadastro), emissor(usuario), nivel, agora.atZone(fuso),
                destinatarios, alteracao, situacao, medidas, horas);
        return new NovoDocumento(TipoDocumento.MENSAGEM_NOTIFICACAO, nivel, texto);
    }

    private static DocumentosPae.Barragem dados(CadastroBarragem c) {
        return new DocumentosPae.Barragem(
                c.nome(), c.empreendedor(), String.join(", ", c.municipios()) + "/" + c.uf().name(), c.cursoDagua());
    }

    private static DocumentosPae.Emissor emissor(Usuario u) {
        return new DocumentosPae.Emissor(u.nome(), u.cargo(), u.registroProfissional(), u.telefone(), u.email());
    }

    private static Instant prazo(Instant agora, Integer horas) {
        if (horas == null) {
            return null;
        }
        if (horas < 1) {
            throw new IllegalArgumentException("O prazo da próxima comunicação deve ser de pelo menos 1 hora: " + horas);
        }
        return agora.plus(Duration.ofHours(horas));
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }
}
