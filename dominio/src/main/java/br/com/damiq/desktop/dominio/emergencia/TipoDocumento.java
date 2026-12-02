package br.com.damiq.desktop.dominio.emergencia;

/** Formulários do PAE (cap. 11) emitidos durante uma emergência. */
public enum TipoDocumento {
    DECLARACAO_INICIO("Declaração de início de emergência"),
    MENSAGEM_NOTIFICACAO("Mensagem de notificação"),
    DECLARACAO_ENCERRAMENTO("Declaração de encerramento de emergência");

    private final String titulo;

    TipoDocumento(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }
}
