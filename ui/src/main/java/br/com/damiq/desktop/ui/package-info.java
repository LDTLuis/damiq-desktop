/**
 * Interface do DAMIQ Desktop em JavaFX (adaptador de entrada da arquitetura hexagonal).
 *
 * <p>Depende só do módulo {@code aplicacao}: as telas chamam os casos de uso e nunca o banco, o motor ou o Spring.
 * Quem cria os controladores e entrega os casos de uso a eles é o módulo {@code inicializacao}
 * ({@code FXMLLoader.setControllerFactory}).
 *
 * <p>Cada tela tem três peças: a visão ({@code .fxml} em {@code src/main/resources}, mesmo pacote), o
 * controlador (liga a visão aos casos de uso e trata os erros) e o modelo da tela (estado em propriedades
 * JavaFX, testável sem abrir janela).
 */
package br.com.damiq.desktop.ui;
