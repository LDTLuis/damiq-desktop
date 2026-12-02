package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.aplicacao.notificacao.ConsultarAcionamento;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Emergências do PAE da barragem (RF-06/RF-08): a aberta, o histórico e uma emergência completa, com quem acionar
 * no nível atual e o que ainda falta fazer. Exige {@link Permissao#CONSULTAR_DADOS} na barragem.
 */
public final class ConsultarEmergencias {

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH'h'mm", Locale.forLanguageTag("pt-BR"));

    private final RepositorioEmergencias emergencias;
    private final ConsultarAcionamento acionamento;
    private final ControleAcesso controle;
    private final Clock relogio;
    private final ZoneId fuso;

    /** @param fuso fuso das datas escritas nas pendências */
    public ConsultarEmergencias(RepositorioEmergencias emergencias, ConsultarAcionamento acionamento,
            ControleAcesso controle, Clock relogio, ZoneId fuso) {
        this.emergencias = Validacao.obrigatorio(emergencias, "repositório de emergências");
        this.acionamento = Validacao.obrigatorio(acionamento, "consulta de acionamento");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
        this.relogio = Validacao.obrigatorio(relogio, "relógio");
        this.fuso = Validacao.obrigatorio(fuso, "fuso");
    }

    /**
     * A emergência aberta da barragem, completa.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public Optional<EmergenciaCompleta> aberta(BarragemId barragem) {
        exigirAcesso(barragem);
        return emergencias.aberta(barragem).map(this::completa);
    }

    /**
     * Emergências da barragem, da mais recente à mais antiga.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public List<Emergencia> listar(BarragemId barragem) {
        exigirAcesso(barragem);
        return emergencias.listar(barragem);
    }

    /**
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     * @throws IllegalArgumentException se a emergência não existir nessa barragem
     */
    public EmergenciaCompleta buscar(BarragemId barragem, long id) {
        exigirAcesso(barragem);
        return emergencias.buscar(barragem, id).map(this::completa)
                .orElseThrow(() -> new IllegalArgumentException("Emergência não encontrada: " + id));
    }

    private EmergenciaCompleta completa(Emergencia emergencia) {
        var documentos = emergencias.documentos(emergencia.id());
        var acionamentos = emergencias.acionamentos(emergencia.id());
        if (!emergencia.aberta()) {
            return new EmergenciaCompleta(emergencia, documentos, acionamentos, null, List.of());
        }
        var aAcionar = acionamento.para(emergencia.barragem(), emergencia.nivel().numero());
        var pendencias = new ArrayList<String>();

        var acionados = acionamentos.stream().map(AcionamentoRegistrado::contato).collect(Collectors.toSet());
        for (var contato : aAcionar.contatos()) {
            var chaves = new HashSet<String>();
            chaves.add(contato.titular().chave());
            contato.substitutos().forEach(s -> chaves.add(s.chave()));
            if (chaves.stream().noneMatch(acionados::contains)) {
                pendencias.add("Acionar " + contato.titular().entidade() + " (" + papel(contato.titular().papel()) + ")");
            }
        }

        var porContato = acionamentos.stream().collect(Collectors.groupingBy(
                AcionamentoRegistrado::contato, java.util.LinkedHashMap::new, Collectors.toList()));
        porContato.values().forEach(doContato -> {
            if (doContato.stream().noneMatch(AcionamentoRegistrado::confirmado)) {
                pendencias.add("Aguardando a confirmação de recebimento de " + doContato.getFirst().entidade());
            }
        });

        var prazo = emergencia.proximaComunicacaoEm();
        if (prazo != null && relogio.instant().isAfter(prazo)) {
            pendencias.add("Nova comunicação atrasada: estava prevista para " + DATA_HORA.format(prazo.atZone(fuso)));
        }
        pendencias.addAll(aAcionar.pendencias());
        return new EmergenciaCompleta(emergencia, documentos, acionamentos, aAcionar, pendencias);
    }

    private static String papel(Enum<?> papel) {
        return papel.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private void exigirAcesso(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_DADOS, Validacao.obrigatorio(barragem, "barragem"));
    }
}
