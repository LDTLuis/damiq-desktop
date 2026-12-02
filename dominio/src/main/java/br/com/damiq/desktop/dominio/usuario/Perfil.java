package br.com.damiq.desktop.dominio.usuario;

import java.util.EnumSet;
import java.util.Set;

/**
 * Perfil de acesso do usuário (RF-01), definido pelo administrador na Central. Cada perfil tem um conjunto fixo
 * de permissões padrão; no cadastro de cada usuário, a Central pode retirar alguma delas ou liberar uma
 * {@linkplain Permissao#liberavel() liberável} ({@link PermissoesIndividuais}).
 */
public enum Perfil {
    /** Gestão da barragem no Desktop: tem todas as permissões (a Central pode retirar alguma de um usuário). */
    ADMINISTRADOR(EnumSet.allOf(Permissao.class)),
    /** Responsável técnico: acompanha e reconhece alertas, executa cálculos; assina laudos (exige CREA). */
    ENGENHEIRO(EnumSet.of(
            Permissao.CONSULTAR_DADOS, Permissao.REGISTRAR_LEITURAS, Permissao.RECONHECER_NOTIFICACOES,
            Permissao.EXECUTAR_CALCULOS, Permissao.GERIR_EMERGENCIA, Permissao.REGISTRAR_ACIONAMENTOS)),
    /** Faz as leituras em campo e as registra no sistema. */
    TECNICO_CAMPO(EnumSet.of(
            Permissao.CONSULTAR_DADOS, Permissao.REGISTRAR_LEITURAS, Permissao.REGISTRAR_ACIONAMENTOS));

    private final Set<Permissao> permissoes;

    Perfil(Set<Permissao> permissoes) {
        this.permissoes = permissoes;
    }

    public boolean permite(Permissao permissao) {
        return permissoes.contains(permissao);
    }

    /** Perfis que assinam documentos técnicos e por isso precisam de registro profissional (CREA). */
    public boolean exigeRegistroProfissional() {
        return this == ENGENHEIRO;
    }
}
