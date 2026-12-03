package br.com.damiq.desktop.inicializacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.damiq.desktop.aplicacao.barragem.ConsultarBarragens;
import br.com.damiq.desktop.aplicacao.usuario.Entrar;
import br.com.damiq.desktop.dominio.usuario.Perfil;
import br.com.damiq.desktop.ui.acesso.EntrarControlador;
import br.com.damiq.desktop.ui.acesso.TrocarSenhaControlador;
import br.com.damiq.desktop.ui.comum.Formatos;
import br.com.damiq.desktop.ui.comum.Navegador;
import br.com.damiq.desktop.ui.comum.SegundoPlano;
import br.com.damiq.desktop.ui.painel.PainelControlador;
import br.com.damiq.desktop.ui.principal.PrincipalControlador;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

/** Montagem da interface pelo Spring, sem abrir janela, e os dados de demonstração de {@code docs/demonstracao}. */
class ConfiguracaoInterfaceTest {

    @TempDir
    Path dados;

    private AnnotationConfigApplicationContext contexto() {
        var contexto = new AnnotationConfigApplicationContext();
        contexto.getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource("teste", Map.of("damiq.dados.diretorio", dados.toString())));
        contexto.register(ConfiguracaoAplicacao.class, ConfiguracaoInterface.class);
        contexto.refresh();
        return contexto;
    }

    @Test
    void controladoresSaoCriadosPeloSpringACadaTela() {
        try (var contexto = contexto()) {
            for (var tipo : new Class<?>[] {
                EntrarControlador.class, TrocarSenhaControlador.class, PrincipalControlador.class, PainelControlador.class,
                br.com.damiq.desktop.ui.configuracao.ConfiguracoesControlador.class
            }) {
                assertNotSame(contexto.getBean(tipo), contexto.getBean(tipo), tipo.getSimpleName() + " deve ser protótipo");
            }
            assertSame(contexto.getBean(Navegador.class), contexto.getBean(Navegador.class));
            assertSame(contexto.getBean(SegundoPlano.class), contexto.getBean(SegundoPlano.class));
            assertEquals(ZoneId.of("America/Sao_Paulo"), contexto.getBean(Formatos.class).fuso());
        }
    }

    @Test
    void dadosDeDemonstracaoSincronizamEPermitemEntrar() throws IOException {
        copiar(Path.of("..", "docs", "demonstracao", "dados"), dados);

        try (var contexto = contexto()) {
            // o motor pode faltar aqui: a inicialização segue com a cópia local, como no aplicativo
            DamiqDesktop.prepararBack(contexto);

            for (var login : new String[] {"admin.demo", "eng.demo", "tecnico.demo"}) {
                var usuario = contexto.getBean(Entrar.class).executar(login, "Demo2026damiq".toCharArray());
                assertEquals("barragem-demo", usuario.barragem().valor());
                var barragem = usuario.trocarSenha() ? null : contexto.getBean(ConsultarBarragens.class).doUsuario();
                if (barragem != null) {
                    assertTrue(barragem.teste(), "a barragem de demonstração é de teste");
                }
                assertEquals(login.equals("tecnico.demo"), usuario.trocarSenha());
                if (login.equals("admin.demo")) {
                    assertEquals(Perfil.ADMINISTRADOR, usuario.perfil());
                }
            }
        }
    }

    private static void copiar(Path origem, Path destino) throws IOException {
        try (var caminhos = Files.walk(origem)) {
            for (var caminho : caminhos.toList()) {
                var alvo = destino.resolve(origem.relativize(caminho).toString());
                if (Files.isDirectory(caminho)) {
                    Files.createDirectories(alvo);
                } else {
                    Files.copy(caminho, alvo);
                }
            }
        }
    }
}
