package br.com.damiq.desktop.aplicacao.emergencia;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.emergencia.TipoDocumento;
import java.time.Instant;

/**
 * Formulário do PAE emitido numa emergência, com o texto exatamente como saiu (para copiar, imprimir e auditar).
 *
 * @param emitidoPor login de quem emitiu (o texto sai em nome dessa pessoa)
 */
public record DocumentoEmitido(
        long id, TipoDocumento tipo, NivelEmergencia nivel, Instant emitidoEm, String emitidoPor, String texto) {

    public DocumentoEmitido {
        Validacao.obrigatorio(tipo, "tipo do documento");
        Validacao.obrigatorio(nivel, "nível");
        Validacao.obrigatorio(emitidoEm, "momento da emissão");
        emitidoPor = Validacao.textoObrigatorio(emitidoPor, "quem emitiu");
        texto = Validacao.textoObrigatorio(texto, "texto do documento");
    }
}
