package br.com.damiq.desktop.ui.comum;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executa casos de uso fora da thread da tela (regra 5 do Guia do front): o motor pode levar até 60 s. O resultado
 * e a falha voltam na thread da tela, prontos para atualizar o modelo.
 */
public final class SegundoPlano {

    private static final Logger LOG = LoggerFactory.getLogger(SegundoPlano.class);

    private final ExecutorService executor;

    public SegundoPlano() {
        var contador = new AtomicInteger();
        this.executor = Executors.newCachedThreadPool(tarefa -> {
            var thread = new Thread(tarefa, "damiq-segundo-plano-" + contador.incrementAndGet());
            // não segura o aplicativo aberto depois que a janela fecha
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * @param trabalho chamada ao caso de uso (roda em segundo plano)
     * @param aoConcluir recebe o resultado na thread da tela
     * @param aoFalhar recebe a exceção na thread da tela; ela já foi registrada no log
     * @return a tarefa, para ligar um indicador de progresso ({@code runningProperty})
     */
    public <T> Task<T> executar(Callable<T> trabalho, Consumer<T> aoConcluir, Consumer<Throwable> aoFalhar) {
        var tarefa = new Task<T>() {
            @Override
            protected T call() throws Exception {
                return trabalho.call();
            }
        };
        tarefa.setOnSucceeded(evento -> aoConcluir.accept(tarefa.getValue()));
        tarefa.setOnFailed(evento -> {
            var erro = tarefa.getException();
            LOG.warn("Operação em segundo plano falhou: {}", erro.toString(), erro);
            aoFalhar.accept(erro);
        });
        executor.execute(tarefa);
        return tarefa;
    }

    /** Encerra as threads ao fechar o aplicativo. */
    public void encerrar() {
        executor.shutdownNow();
    }
}
