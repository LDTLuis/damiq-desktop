package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.aplicacao.motor.DescricaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.motor.MotorCalculo;
import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.util.List;
import java.util.Optional;

/**
 * Catálogo dos cálculos de engenharia (RF-04), para montar a lista e o formulário de cada cálculo a partir dos
 * campos que o motor descreve. O catálogo só muda com a versão do motor, por isso é buscado uma vez e guardado em
 * memória enquanto o aplicativo estiver aberto.
 */
public final class ConsultarCatalogoCalculos {

    private final MotorCalculo motor;
    private final ControleAcesso controle;
    private volatile List<DescricaoCalculo> catalogo;

    public ConsultarCatalogoCalculos(MotorCalculo motor, ControleAcesso controle) {
        this.motor = Validacao.obrigatorio(motor, "motor de cálculo");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Todos os cálculos, na ordem do motor (agrupados por módulo).
     *
     * @throws AcessoNegadoException se ninguém estiver conectado ou o perfil não permitir consultar
     * @throws FalhaMotorException se o motor falhar na primeira consulta
     */
    public List<DescricaoCalculo> listar() {
        controle.exigir(Permissao.CONSULTAR_DADOS);
        var atual = catalogo;
        if (atual == null) {
            synchronized (this) {
                if (catalogo == null) {
                    catalogo = List.copyOf(motor.listarCalculos());
                }
                atual = catalogo;
            }
        }
        return atual;
    }

    /** Um cálculo pelo identificador (ex.: {@code percolacao.piping}). */
    public Optional<DescricaoCalculo> buscar(String id) {
        return listar().stream().filter(c -> c.id().equals(id)).findFirst();
    }
}
