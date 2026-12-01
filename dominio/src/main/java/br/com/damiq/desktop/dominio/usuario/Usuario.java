package br.com.damiq.desktop.dominio.usuario;

import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Usuário do Desktop (sem o hash da senha): a cópia do cadastro da Central mais a situação do acesso neste
 * aparelho.
 *
 * @param tentativasFalhas tentativas de acesso malsucedidas seguidas; zera no acesso bem-sucedido
 * @param ultimoAcesso último acesso bem-sucedido neste aparelho; nulo se nunca entrou
 * @param permissoesLiberadas permissões dadas a este usuário além das do perfil, no cadastro da Central (só as
 *     {@linkplain Permissao#liberavel() liberáveis})
 */
public record Usuario(
        UsuarioId id,
        BarragemId barragem,
        Login login,
        Perfil perfil,
        String nome,
        String email,
        String telefone,
        String cargo,
        String registroProfissional,
        boolean bloqueado,
        int tentativasFalhas,
        boolean trocarSenha,
        Instant ultimoAcesso,
        Set<Permissao> permissoesLiberadas) {

    public Usuario {
        Validacao.obrigatorio(id, "identificador do usuário");
        Validacao.obrigatorio(barragem, "barragem do usuário " + login);
        Validacao.obrigatorio(login, "login");
        Validacao.obrigatorio(perfil, "perfil do usuário " + login);
        nome = Validacao.textoObrigatorio(nome, "nome do usuário " + login);
        email = email(email, login);
        telefone = opcional(telefone);
        cargo = opcional(cargo);
        registroProfissional = registroProfissional(registroProfissional, perfil, login);
        permissoesLiberadas = permissoesLiberadas(permissoesLiberadas, login);
        if (tentativasFalhas < 0) {
            throw new IllegalArgumentException("tentativas malsucedidas não pode ser negativo: " + tentativasFalhas);
        }
    }

    /** Usuário só com as permissões do perfil. */
    public Usuario(UsuarioId id, BarragemId barragem, Login login, Perfil perfil, String nome, String email,
            String telefone, String cargo, String registroProfissional, boolean bloqueado, int tentativasFalhas,
            boolean trocarSenha, Instant ultimoAcesso) {
        this(id, barragem, login, perfil, nome, email, telefone, cargo, registroProfissional, bloqueado,
                tentativasFalhas, trocarSenha, ultimoAcesso, Set.of());
    }

    /** O perfil tem a permissão, ou ela foi liberada para este usuário. */
    public boolean permite(Permissao permissao) {
        return perfil.permite(permissao) || permissoesLiberadas.contains(permissao);
    }

    public Optional<Instant> ultimoAcessoOpcional() {
        return Optional.ofNullable(ultimoAcesso);
    }

    static String email(String email, Login login) {
        var valor = Validacao.textoObrigatorio(email, "e-mail do usuário " + login);
        var arroba = valor.indexOf('@');
        if (arroba < 1 || arroba != valor.lastIndexOf('@') || arroba == valor.length() - 1 || valor.contains(" ")) {
            throw new IllegalArgumentException("e-mail do usuário " + login + " inválido: " + valor);
        }
        return valor;
    }

    static String registroProfissional(String registro, Perfil perfil, Login login) {
        var valor = opcional(registro);
        if (valor == null && perfil != null && perfil.exigeRegistroProfissional()) {
            throw new IllegalArgumentException(
                    "registro profissional (CREA) é obrigatório para o perfil " + perfil + " (usuário " + login + ")");
        }
        return valor;
    }

    static Set<Permissao> permissoesLiberadas(Set<Permissao> permissoes, Login login) {
        if (permissoes == null || permissoes.isEmpty()) {
            return Set.of();
        }
        for (var permissao : permissoes) {
            if (permissao == null || !permissao.liberavel()) {
                throw new IllegalArgumentException(
                        "a permissão " + permissao + " não pode ser liberada por usuário (usuário " + login + ")");
            }
        }
        return Set.copyOf(EnumSet.copyOf(permissoes));
    }

    static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
