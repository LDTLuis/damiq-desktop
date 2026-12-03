package br.com.damiq.desktop.ui.painel;

import java.util.List;

/**
 * Resultado de uma importação de leituras, como a tela mostra.
 *
 * @param texto MSG-15, ex.: "Importação concluída: 3 leituras gravadas, 1 recusada e 0 já registradas"
 * @param recusas MSG-16, uma por leitura recusada, ex.: "Linha 5 — Valor não numérico: 'sem leitura'"
 * @param alertas texto dos alertas gerados (vazio se nenhum)
 */
public record ResumoImportacao(
        String arquivo, int gravadas, int jaRegistradas, int recusadas, String texto, List<String> recusas,
        String alertas) {

    public ResumoImportacao {
        recusas = List.copyOf(recusas);
    }

    /** Detalhes para a área rolável do resumo: alertas e leituras recusadas. */
    public String detalhes() {
        var partes = new StringBuilder();
        if (!alertas.isBlank()) {
            partes.append(alertas);
        }
        if (!recusas.isEmpty()) {
            if (!partes.isEmpty()) {
                partes.append("\n\n");
            }
            partes.append("Leituras recusadas:\n").append(String.join("\n", recusas));
        }
        return partes.toString();
    }
}
