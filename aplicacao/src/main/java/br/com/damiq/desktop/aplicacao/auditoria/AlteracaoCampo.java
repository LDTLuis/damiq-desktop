package br.com.damiq.desktop.aplicacao.auditoria;

import br.com.damiq.desktop.dominio.Validacao;

/**
 * Um campo que mudou, com o valor antes e depois, em texto como está no banco (datas ISO-8601 UTC, booleanos 0/1,
 * JSON como texto). Vazio ({@code null}) quando o campo não tinha valor. A senha aparece só como "(oculta)" →
 * "(alterada)".
 *
 * @param campo nome da coluna (ex.: {@code nome}, {@code excluido_em})
 */
public record AlteracaoCampo(String campo, String antes, String depois) {

    public AlteracaoCampo {
        Validacao.textoObrigatorio(campo, "campo");
    }
}
