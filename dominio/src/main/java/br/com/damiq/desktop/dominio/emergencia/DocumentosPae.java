package br.com.damiq.desktop.dominio.emergencia;

import br.com.damiq.desktop.dominio.Validacao;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Textos dos formulários do PAE (cap. 11): declaração de início, declaração de encerramento e mensagem de
 * notificação, preenchidos com o cadastro da barragem e assinados por quem os emitiu. O texto gerado é o que fica
 * gravado, exatamente como foi emitido.
 */
public final class DocumentosPae {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH'h'mm", PT_BR);
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter POR_EXTENSO = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT_BR);

    private DocumentosPae() {}

    /** Quem emite o documento: o usuário conectado. */
    public record Emissor(String nome, String cargo, String registroProfissional, String telefone, String email) {

        public Emissor {
            nome = Validacao.textoObrigatorio(nome, "nome de quem emite");
        }

        /** Ex.: "Ana Souza, Engenheira de segurança de barragens, CREA-GO 1234/D". */
        String identificacao() {
            var partes = new ArrayList<String>();
            partes.add(nome);
            if (cargo != null) {
                partes.add(cargo);
            }
            if (registroProfissional != null) {
                partes.add(registroProfissional);
            }
            return String.join(", ", partes);
        }

        /** Ex.: "pelo telefone (62) 99999-0001 e e-mail ana@x.com"; sem nenhum, "pelos contatos do PAE". */
        String contatos() {
            var partes = new ArrayList<String>();
            if (telefone != null) {
                partes.add("telefone " + telefone);
            }
            if (email != null) {
                partes.add("e-mail " + email);
            }
            return partes.isEmpty() ? "pelos contatos do PAE" : "pelo " + String.join(" e ", partes);
        }
    }

    /**
     * Dados da barragem que entram nos formulários.
     *
     * @param municipio município (ou municípios) e UF, ex.: "Goiânia/GO"
     */
    public record Barragem(String nome, String empreendedor, String municipio, String cursoDagua) {

        public Barragem {
            nome = Validacao.textoObrigatorio(nome, "nome da barragem");
            empreendedor = Validacao.textoObrigatorio(empreendedor, "empreendedor");
            municipio = Validacao.textoObrigatorio(municipio, "município");
            cursoDagua = Validacao.textoObrigatorio(cursoDagua, "curso d'água");
        }
    }

    public static String declaracaoInicio(
            Barragem barragem, Emissor emissor, NivelEmergencia nivel, ZonedDateTime momento, String causa) {
        return String.join("\n",
                "DECLARAÇÃO DE INÍCIO DE EMERGÊNCIA",
                "URGENTE",
                "",
                "Situação: " + nivel.rotulo(),
                "Empreendedor: " + barragem.empreendedor(),
                "Barragem: " + barragem.nome(),
                "",
                "Eu, " + emissor.identificacao() + ", no âmbito do Plano de Ação de Emergência (PAE) da "
                        + barragem.nome() + ", efetuo o registro da Declaração de Início de Emergência, na situação de "
                        + nivel.rotulo() + ", para a " + barragem.nome() + " a partir das " + HORA.format(momento)
                        + " de " + DATA.format(momento) + ", em função da ocorrência de: "
                        + Validacao.textoObrigatorio(causa, "causa da emergência"),
                "",
                local(barragem, momento),
                emissor.identificacao(),
                "",
                "FIM DE MENSAGEM");
    }

    public static String declaracaoEncerramento(
            Barragem barragem, Emissor emissor, NivelEmergencia nivel, ZonedDateTime momento, String observacao) {
        var linhas = new ArrayList<>(List.of(
                "DECLARAÇÃO DE ENCERRAMENTO DE EMERGÊNCIA",
                "URGENTE",
                "",
                "Situação: " + nivel.rotulo(),
                "Empreendedor: " + barragem.empreendedor(),
                "Barragem: " + barragem.nome(),
                "",
                "Eu, " + emissor.identificacao() + ", no âmbito do Plano de Ação de Emergência (PAE) da "
                        + barragem.nome() + ", efetuo o registro da Declaração de Encerramento de Emergência, na "
                        + "situação de " + nivel.rotulo() + ", para a " + barragem.nome() + " a partir das "
                        + HORA.format(momento) + " de " + DATA.format(momento) + ", em função da recuperação das "
                        + "condições adequadas de segurança da barragem e eliminação do risco de ruptura."));
        if (observacao != null && !observacao.isBlank()) {
            linhas.add("Observação: " + observacao.strip());
        }
        linhas.addAll(List.of("", local(barragem, momento), emissor.identificacao(), "", "FIM DE MENSAGEM"));
        return String.join("\n", linhas);
    }

    /**
     * @param destinatarios entidades que recebem a mensagem neste nível, na ordem de acionamento
     * @param alteracao {@code true} quando o nível mudou numa emergência já declarada
     * @param medidas medidas adotadas; {@code null} = o texto padrão do PAE
     * @param horasProximaComunicacao prazo da próxima comunicação; {@code null} = "quando houver mudança"
     */
    public static String mensagemNotificacao(Barragem barragem, Emissor emissor, NivelEmergencia nivel,
            ZonedDateTime momento, List<String> destinatarios, boolean alteracao, String situacao, String medidas,
            Integer horasProximaComunicacao) {
        var linhas = new ArrayList<String>();
        linhas.add("MENSAGEM DE NOTIFICAÇÃO");
        linhas.add("");
        linhas.add("Mensagem resultante da aplicação do Plano de Ação de Emergência (PAE) da " + barragem.nome()
                + " em " + DATA.format(momento) + ".");
        linhas.add("Município: " + barragem.municipio());
        linhas.add("Rio: " + barragem.cursoDagua());
        linhas.add("");
        linhas.add("A partir das " + HORA.format(momento) + " de " + DATA.format(momento)
                + ", está ativado o nível de resposta: " + nivel.rotulo() + ".");
        linhas.add("");
        linhas.add("1) Esta mensagem está sendo enviada simultaneamente para:");
        if (destinatarios.isEmpty()) {
            linhas.add("- (nenhum contato do PAE cadastrado para este nível)");
        }
        destinatarios.forEach(d -> linhas.add("- " + d));
        linhas.add("");
        linhas.add("2) Descrição da situação (causas, evolução)");
        linhas.add(Validacao.textoObrigatorio(situacao, "descrição da situação"));
        linhas.add("");
        linhas.add("3) Medidas adotadas");
        linhas.add(medidas != null && !medidas.isBlank() ? medidas.strip()
                : "As circunstâncias ocorridas exigem precaução e a colocação em ação das recomendações e "
                        + "atividades delineadas em sua cópia do PAE da " + barragem.nome()
                        + " e nos respectivos mapas de inundação.");
        linhas.add("");
        linhas.add("Esta é uma mensagem de " + (alteracao ? "alteração" : "declaração") + " do nível de segurança, "
                + "feita por " + emissor.identificacao() + ".");
        linhas.add("Solicitamos confirmar seu recebimento a " + emissor.nome() + ", " + emissor.contatos() + ".");
        linhas.add("Nós o manteremos atualizado da situação em caso de mudança do nível de segurança, sua resolução "
                + "ou piora. " + (horasProximaComunicacao != null
                        ? "Nova comunicação será emitida dentro de " + horasProximaComunicacao + " hora"
                                + (horasProximaComunicacao == 1 ? "" : "s") + "."
                        : "Nova comunicação será emitida a cada mudança."));
        linhas.add("");
        linhas.add("FIM DE MENSAGEM");
        return String.join("\n", linhas);
    }

    private static String local(Barragem barragem, ZonedDateTime momento) {
        return barragem.municipio() + ", " + POR_EXTENSO.format(momento) + ".";
    }
}
