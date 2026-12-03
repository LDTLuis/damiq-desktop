package br.com.damiq.desktop.ui.comum;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.emergencia.NivelEmergencia;
import br.com.damiq.desktop.dominio.medicao.TipoMedicao;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Textos da tela a partir dos tipos do back: datas e horas no fuso do usuário (o back trabalha em UTC), números no
 * formato brasileiro e rótulos de severidades, tipos de medição, perfis e níveis de resposta.
 */
public final class Formatos {

    /** Fuso padrão das telas; o mesmo dos formulários do PAE. */
    public static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATA_HORA_CURTA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final ZoneId fuso;

    public Formatos(ZoneId fuso) {
        this.fuso = Validacao.obrigatorio(fuso, "fuso");
    }

    public Formatos() {
        this(FUSO_PADRAO);
    }

    public ZoneId fuso() {
        return fuso;
    }

    /** Ex.: "02/12/2026 14:30". */
    public String dataHora(Instant momento) {
        return momento == null ? "" : DATA_HORA.format(momento.atZone(fuso));
    }

    public String dataHora(OffsetDateTime momento) {
        return momento == null ? "" : dataHora(momento.toInstant());
    }

    /** Ex.: "02/12 14:30", para eixos de gráfico. */
    public String dataHoraCurta(Instant momento) {
        return momento == null ? "" : DATA_HORA_CURTA.format(momento.atZone(fuso));
    }

    /** Ex.: "02/12", para o eixo de tempo dos gráficos (períodos de dias). */
    public String dia(Instant momento) {
        return momento == null ? "" : DIA.format(momento.atZone(fuso));
    }

    /** Até duas casas decimais, com vírgula: "1.234,5". */
    public String numero(double valor) {
        var formato = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(BRASIL));
        return formato.format(valor);
    }

    /** Ex.: "240,5 kPa". */
    public String valor(double valor, String unidade) {
        return unidade == null || unidade.isBlank() ? numero(valor) : numero(valor) + " " + unidade;
    }

    public String severidade(Severidade severidade) {
        return switch (severidade) {
            case OK -> "Normal";
            case AVISO -> "Aviso";
            case ALERTA -> "Alerta";
            case CRITICO -> "Crítico";
        };
    }

    public String tipoMedicao(TipoMedicao tipo) {
        return switch (tipo) {
            case NIVEL -> "Nível";
            case PRESSAO -> "Pressão";
            case VAZAO -> "Vazão";
            case DESLOCAMENTO -> "Deslocamento";
        };
    }

    public String perfil(Perfil perfil) {
        return switch (perfil) {
            case ADMINISTRADOR -> "Administrador";
            case ENGENHEIRO -> "Engenheiro";
            case TECNICO_CAMPO -> "Técnico de campo";
        };
    }

    /** Nível de resposta do PAE: 0 é a situação normal; 1 a 3, os níveis de emergência. */
    public String nivelResposta(int nivel) {
        return nivel == 0 ? "Nível 0 – normal" : NivelEmergencia.de(nivel).rotulo();
    }

    /** Ex.: "NÍVEL 2 – AMARELO", para a barra de contexto. */
    public String nivelRespostaCaixaAlta(int nivel) {
        return nivelResposta(nivel).toUpperCase(BRASIL);
    }

    /**
     * Símbolo de cada severidade: a forma distingue o estado mesmo para quem não distingue as cores (● normal,
     * ▲ aviso, ◆ alerta, ■ crítico).
     */
    public static String simbolo(Severidade severidade) {
        return switch (severidade) {
            case OK -> "●";
            case AVISO -> "▲";
            case ALERTA -> "◆";
            case CRITICO -> "■";
        };
    }

    /** Ex.: "◆ Alerta". */
    public String estado(Severidade severidade) {
        return simbolo(severidade) + " " + severidade(severidade);
    }

    /** Ex.: "horário de America/Sao_Paulo (UTC−03:00)", para a barra de status. */
    public String descricaoFuso() {
        var deslocamento = fuso.getRules().getOffset(Instant.now()).getId().replace("-", "−");
        var nome = fuso.equals(FUSO_PADRAO) ? "horário de Brasília" : "fuso " + fuso.getId();
        return nome + " (UTC" + deslocamento + ")";
    }

    /** Classe CSS da severidade, ex.: "severidade-alerta". */
    public static String estilo(Severidade severidade) {
        return "severidade-" + severidade.name().toLowerCase(Locale.ROOT);
    }
}
