package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.barragem.ContatoBarragem;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Emergências do PAE, seus documentos e acionamentos. As gravações são feitas em nome do usuário corrente (que
 * vira quem declarou, emitiu ou acionou); a marcação de teste vem da barragem. Cada abertura, mudança de nível ou
 * encerramento é gravado numa única transação com os documentos emitidos. Registros excluídos ficam de fora.
 */
public interface RepositorioEmergencias {

    /** Documento a gravar junto com a operação; o momento da emissão é o da operação. */
    record NovoDocumento(TipoDocumento tipo, NivelEmergencia nivel, String texto) {

        public NovoDocumento {
            Validacao.obrigatorio(tipo, "tipo do documento");
            Validacao.obrigatorio(nivel, "nível do documento");
            texto = Validacao.textoObrigatorio(texto, "texto do documento");
        }
    }

    /**
     * @return identificador da emergência
     * @throws IllegalStateException se a barragem já tiver uma emergência aberta
     */
    long abrir(BarragemId barragem, NivelEmergencia nivel, String descricao, String medidas, Long notificacao,
            Instant iniciadaEm, Instant proximaComunicacaoEm, List<NovoDocumento> documentos);

    /** A emergência aberta da barragem (há no máximo uma). */
    Optional<Emergencia> aberta(BarragemId barragem);

    Optional<Emergencia> buscar(BarragemId barragem, long id);

    /** Emergências da barragem, da mais recente à mais antiga. */
    List<Emergencia> listar(BarragemId barragem);

    void alterarNivel(long emergencia, NivelEmergencia nivel, String descricao, String medidas, Instant em,
            Instant proximaComunicacaoEm, List<NovoDocumento> documentos);

    void encerrar(long emergencia, Instant encerradaEm, String observacao, List<NovoDocumento> documentos);

    /** Do mais antigo ao mais novo. */
    List<DocumentoEmitido> documentos(long emergencia);

    /** @return identificador do acionamento */
    long registrarAcionamento(long emergencia, ContatoBarragem contato, NivelEmergencia nivel, String meio,
            Instant acionadoEm, String observacao);

    /** O acionamento, se for de uma emergência dessa barragem. */
    Optional<AcionamentoRegistrado> buscarAcionamento(BarragemId barragem, long id);

    /** @return {@code false} se o recebimento já tinha sido confirmado */
    boolean confirmar(long acionamento, Instant confirmadoEm, String quemConfirmou, String observacao);

    /** Do mais antigo ao mais novo. */
    List<AcionamentoRegistrado> acionamentos(long emergencia);
}
