package br.com.damiq.desktop.dominio.usuario;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ajustes das permissões de um usuário em relação ao perfil dele, feitos pelo administrador no cadastro da
 * Central: permissões {@linkplain Permissao#liberavel() liberáveis} dadas a mais e permissões padrão do perfil
 * retiradas. O que vale é: (perfil + liberadas) − retiradas.
 *
 * @param liberadas permissões que o perfil não tem e foram dadas a este usuário (só as liberáveis)
 * @param retiradas permissões padrão do perfil que este usuário não tem
 */
public record PermissoesIndividuais(Set<Permissao> liberadas, Set<Permissao> retiradas) {

    /** Só as permissões do perfil. */
    public static final PermissoesIndividuais NENHUMA = new PermissoesIndividuais(Set.of(), Set.of());

    public PermissoesIndividuais {
        liberadas = copia(liberadas);
        retiradas = copia(retiradas);
    }

    public static PermissoesIndividuais liberando(Permissao... permissoes) {
        return new PermissoesIndividuais(Set.of(permissoes), Set.of());
    }

    public static PermissoesIndividuais retirando(Permissao... permissoes) {
        return new PermissoesIndividuais(Set.of(), Set.of(permissoes));
    }

    /** Se o usuário desse perfil, com estes ajustes, tem a permissão. */
    public boolean permite(Perfil perfil, Permissao permissao) {
        return !retiradas.contains(permissao) && (perfil.permite(permissao) || liberadas.contains(permissao));
    }

    /**
     * Confere os ajustes contra o perfil do usuário.
     *
     * @throws IllegalArgumentException se uma liberada não for liberável, se uma retirada não for padrão do perfil
     *     ou se a mesma permissão for liberada e retirada
     */
    PermissoesIndividuais validadas(Perfil perfil, Login login) {
        for (var permissao : liberadas) {
            if (!permissao.liberavel()) {
                throw new IllegalArgumentException(
                        "a permissão " + permissao + " não pode ser liberada por usuário (usuário " + login + ")");
            }
            if (perfil != null && !permissao.liberavelPara(perfil)) {
                throw new IllegalArgumentException("a permissão " + permissao + " não pode ser liberada para o perfil "
                        + perfil + " (usuário " + login + ")");
            }
            if (retiradas.contains(permissao)) {
                throw new IllegalArgumentException(
                        "a permissão " + permissao + " foi liberada e retirada ao mesmo tempo (usuário " + login + ")");
            }
        }
        for (var permissao : retiradas) {
            if (perfil != null && !perfil.permite(permissao)) {
                throw new IllegalArgumentException("a permissão " + permissao + " não é padrão do perfil " + perfil
                        + " e por isso não pode ser retirada (usuário " + login + ")");
            }
        }
        return this;
    }

    private static Set<Permissao> copia(Set<Permissao> permissoes) {
        if (permissoes == null || permissoes.isEmpty()) {
            return Set.of();
        }
        var copia = EnumSet.noneOf(Permissao.class);
        for (var permissao : permissoes) {
            if (permissao == null) {
                throw new IllegalArgumentException("permissão vazia na lista");
            }
            copia.add(permissao);
        }
        return Set.copyOf(copia);
    }
}
