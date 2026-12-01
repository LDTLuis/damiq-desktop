package br.com.damiq.desktop.aplicacao.calculo;

import br.com.damiq.desktop.aplicacao.usuario.AcessoNegadoException;
import br.com.damiq.desktop.aplicacao.usuario.ControleAcesso;
import br.com.damiq.desktop.dominio.Validacao;
import br.com.damiq.desktop.dominio.barragem.BarragemId;
import br.com.damiq.desktop.dominio.usuario.Permissao;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Histórico dos cálculos de engenharia da barragem (RF-04): a lista, um cálculo completo com a memória, e a cópia
 * do gráfico para onde o usuário escolher (botão "baixar"). Exige {@link Permissao#CONSULTAR_DADOS} na barragem.
 */
public final class ConsultarCalculos {

    private final RepositorioCalculos calculos;
    private final ControleAcesso controle;

    public ConsultarCalculos(RepositorioCalculos calculos, ControleAcesso controle) {
        this.calculos = Validacao.obrigatorio(calculos, "repositório de cálculos");
        this.controle = Validacao.obrigatorio(controle, "controle de acesso");
    }

    /**
     * Cálculos da barragem, do mais recente ao mais antigo.
     *
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     */
    public List<ResumoCalculo> listar(BarragemId barragem) {
        exigirAcesso(barragem);
        return calculos.listar(barragem);
    }

    /**
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     * @throws IllegalArgumentException se o cálculo não existir nessa barragem
     */
    public CalculoRegistrado buscar(BarragemId barragem, long id) {
        exigirAcesso(barragem);
        return calculos.buscar(barragem, id)
                .orElseThrow(() -> new IllegalArgumentException("Cálculo não encontrado: " + id));
    }

    /**
     * Copia a imagem de um gráfico do cálculo para {@code destino} (o arquivo escolhido pelo usuário), substituindo
     * o que houver lá.
     *
     * @param tipo tipo do gráfico (ex.: {@code curva_cota_area_volume})
     * @throws AcessoNegadoException se o usuário conectado não puder consultar dados dessa barragem
     * @throws IllegalArgumentException se o cálculo não existir ou não tiver esse gráfico
     * @throws IllegalStateException se a imagem não estiver mais no aparelho
     */
    public Path baixarGrafico(BarragemId barragem, long id, String tipo, Path destino) {
        Validacao.obrigatorio(destino, "destino");
        var grafico = buscar(barragem, id).resultado().graficos().stream()
                .filter(g -> g.tipo().equals(tipo))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("O cálculo " + id + " não tem o gráfico " + tipo));
        if (!Files.exists(grafico.arquivo())) {
            throw new IllegalStateException("A imagem do gráfico não está mais em " + grafico.arquivo());
        }
        try {
            return Files.copy(grafico.arquivo(), destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível salvar o gráfico em " + destino, e);
        }
    }

    private void exigirAcesso(BarragemId barragem) {
        controle.exigir(Permissao.CONSULTAR_DADOS, Validacao.obrigatorio(barragem, "barragem"));
    }
}
