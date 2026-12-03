package br.com.damiq.desktop.ui;

import br.com.damiq.desktop.dominio.alerta.Alerta;
import br.com.damiq.desktop.dominio.alerta.CategoriaAlerta;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import br.com.damiq.desktop.dominio.alerta.TipoAlerta;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.configuracao.VersaoConfiguracao;
import br.com.damiq.desktop.dominio.instrumento.CodigoInstrumento;
import br.com.damiq.desktop.dominio.usuario.Login;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.dominio.usuario.PermissoesIndividuais;
import br.com.damiq.desktop.dominio.usuario.Usuario;
import br.com.damiq.desktop.dominio.usuario.UsuarioId;
import java.time.OffsetDateTime;

/** Dados de exemplo dos testes das telas. */
public final class Exemplos {

    public static final BarragemId BARRAGEM = new BarragemId("barragem-demo");
    public static final CodigoInstrumento PZ01 = new CodigoInstrumento("PZ-01");

    private Exemplos() {}

    public static Usuario usuario(Perfil perfil) {
        return usuario(perfil, false, PermissoesIndividuais.NENHUMA);
    }

    public static Usuario usuario(Perfil perfil, boolean trocarSenha, PermissoesIndividuais permissoes) {
        var login = perfil.name().toLowerCase().replace('_', '.') + ".demo";
        return new Usuario(new UsuarioId(10), BARRAGEM, new Login(login), perfil, "Fulana de Tal", login + "@exemplo.com.br",
                null, null, perfil == Perfil.ENGENHEIRO ? "CREA-GO 000000/D" : null, false, 0, trocarSenha, null,
                permissoes);
    }

    public static Alerta alertaLimite(Severidade severidade, double limite, String inicio, String fim) {
        return new Alerta(TipoAlerta.LIMITE, CategoriaAlerta.SEGURANCA, PZ01, severidade, OffsetDateTime.parse(inicio),
                OffsetDateTime.parse(fim), 2, limite + 10, "kPa", limite, "acima", false,
                "PZ-01: pressão acima do limite (" + limite + " kPa)", new VersaoConfiguracao("1"));
    }
}
