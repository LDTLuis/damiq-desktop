package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.ContatoBarragem;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** {@link RepositorioEmergencias} em memória; o autor de cada gravação vem de {@code usuario}. */
final class EmergenciasEmMemoria implements RepositorioEmergencias {

    private final Supplier<String> usuario;
    private final Map<Long, Emergencia> emergencias = new LinkedHashMap<>();
    private final List<DocumentoEmitido> documentos = new ArrayList<>();
    private final Map<Long, Long> documentoDa = new LinkedHashMap<>();
    private final Map<Long, AcionamentoRegistrado> acionamentos = new LinkedHashMap<>();
    private long sequencia;

    EmergenciasEmMemoria(Supplier<String> usuario) {
        this.usuario = usuario;
    }

    @Override
    public long abrir(BarragemId barragem, NivelEmergencia nivel, String descricao, String medidas, Long notificacao,
            Instant iniciadaEm, Instant proximaComunicacaoEm, List<NovoDocumento> novos) {
        if (aberta(barragem).isPresent()) {
            throw new IllegalStateException("já há emergência aberta");
        }
        var id = ++sequencia;
        emergencias.put(id, new Emergencia(id, barragem, nivel, descricao, medidas, notificacao, iniciadaEm,
                usuario.get(), proximaComunicacaoEm, null, null, null));
        guardar(id, iniciadaEm, novos);
        return id;
    }

    @Override
    public Optional<Emergencia> aberta(BarragemId barragem) {
        return emergencias.values().stream().filter(e -> e.barragem().equals(barragem) && e.aberta()).findFirst();
    }

    @Override
    public Optional<Emergencia> buscar(BarragemId barragem, long id) {
        return Optional.ofNullable(emergencias.get(id)).filter(e -> e.barragem().equals(barragem));
    }

    @Override
    public List<Emergencia> listar(BarragemId barragem) {
        return emergencias.values().stream().filter(e -> e.barragem().equals(barragem))
                .sorted(Comparator.comparing(Emergencia::iniciadaEm).reversed()).toList();
    }

    @Override
    public void alterarNivel(long id, NivelEmergencia nivel, String descricao, String medidas, Instant em,
            Instant proximaComunicacaoEm, List<NovoDocumento> novos) {
        var e = emergencias.get(id);
        emergencias.put(id, new Emergencia(id, e.barragem(), nivel, descricao, medidas, e.notificacao(), e.iniciadaEm(),
                e.iniciadaPor(), proximaComunicacaoEm, null, null, null));
        guardar(id, em, novos);
    }

    @Override
    public void encerrar(long id, Instant encerradaEm, String observacao, List<NovoDocumento> novos) {
        var e = emergencias.get(id);
        emergencias.put(id, new Emergencia(id, e.barragem(), e.nivel(), e.descricao(), e.medidas(), e.notificacao(),
                e.iniciadaEm(), e.iniciadaPor(), null, encerradaEm, usuario.get(), observacao));
        guardar(id, encerradaEm, novos);
    }

    private void guardar(long emergencia, Instant em, List<NovoDocumento> novos) {
        for (var novo : novos) {
            var id = ++sequencia;
            documentos.add(new DocumentoEmitido(id, novo.tipo(), novo.nivel(), em, usuario.get(), novo.texto()));
            documentoDa.put(id, emergencia);
        }
    }

    @Override
    public List<DocumentoEmitido> documentos(long emergencia) {
        return documentos.stream().filter(d -> documentoDa.get(d.id()) == emergencia).toList();
    }

    @Override
    public long registrarAcionamento(long emergencia, ContatoBarragem contato, NivelEmergencia nivel, String meio,
            Instant acionadoEm, String observacao) {
        var id = ++sequencia;
        acionamentos.put(id, new AcionamentoRegistrado(id, emergencia, contato.chave(), contato.entidade(),
                contato.responsavel(), contato.papel(), nivel, meio, acionadoEm, usuario.get(), observacao,
                null, null, null, null));
        return id;
    }

    @Override
    public Optional<AcionamentoRegistrado> buscarAcionamento(BarragemId barragem, long id) {
        return Optional.ofNullable(acionamentos.get(id))
                .filter(a -> emergencias.get(a.emergencia()).barragem().equals(barragem));
    }

    @Override
    public boolean confirmar(long id, Instant confirmadoEm, String quemConfirmou, String observacao) {
        var a = acionamentos.get(id);
        if (a.confirmado()) {
            return false;
        }
        acionamentos.put(id, new AcionamentoRegistrado(a.id(), a.emergencia(), a.contato(), a.entidade(),
                a.responsavel(), a.papel(), a.nivel(), a.meio(), a.acionadoEm(), a.acionadoPor(), a.observacao(),
                confirmadoEm, usuario.get(), quemConfirmou, observacao));
        return true;
    }

    @Override
    public List<AcionamentoRegistrado> acionamentos(long emergencia) {
        return acionamentos.values().stream().filter(a -> a.emergencia() == emergencia).toList();
    }
}
