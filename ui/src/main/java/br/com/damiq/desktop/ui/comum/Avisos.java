package br.com.damiq.desktop.ui.comum;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.Window;

/** Caixas de diálogo padrão do aplicativo (avisos, erros e resultados). */
public final class Avisos {

    private Avisos() {}

    public static void mostrar(Window dono, Mensagem mensagem) {
        var tipo = mensagem.tipo() == Mensagem.Tipo.ERRO ? Alert.AlertType.ERROR : Alert.AlertType.WARNING;
        var titulo = mensagem.tipo() == Mensagem.Tipo.ERRO ? "Falha" : "Atenção";
        dialogo(dono, tipo, titulo, mensagem.texto(), null).showAndWait();
    }

    /**
     * Resultado de uma operação, com detalhes opcionais (ex.: as leituras recusadas numa importação).
     *
     * @param detalhes texto mostrado numa área rolável abaixo da mensagem; nulo ou vazio para nenhum
     */
    public static void informar(Window dono, String titulo, String texto, String detalhes) {
        dialogo(dono, Alert.AlertType.INFORMATION, titulo, texto, detalhes).showAndWait();
    }

    private static Alert dialogo(Window dono, Alert.AlertType tipo, String titulo, String texto, String detalhes) {
        var alerta = new Alert(tipo, texto, ButtonType.OK);
        alerta.initOwner(dono);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        if (detalhes != null && !detalhes.isBlank()) {
            var area = new TextArea(detalhes);
            area.setEditable(false);
            area.setWrapText(true);
            area.setPrefRowCount(8);
            alerta.getDialogPane().setExpandableContent(area);
            alerta.getDialogPane().setExpanded(true);
        }
        alerta.getDialogPane().setMinWidth(460);
        return alerta;
    }
}
