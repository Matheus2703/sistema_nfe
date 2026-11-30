package br.com.sistemanfe.dfe.teste;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Sefaz falsa em HTTP simples, para testar a conversa dos serviços (mensagem enviada, SOAP action, leitura do
 * retorno) sem TLS. O TLS mútuo é testado à parte em {@code ClienteSefazTlsMutuoTest}.
 */
public final class SefazFalsaHttp implements AutoCloseable {

    /** Uma requisição recebida. */
    public record Recebido(String caminho, String contentType, String corpo) {
    }

    private final HttpServer servidor;
    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final List<Recebido> recebidos = new ArrayList<>();

    /** @param resposta envelope SOAP a devolver, a partir do corpo recebido */
    public SefazFalsaHttp(Function<String, String> resposta) {
        try {
            servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        servidor.createContext("/", troca -> {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            synchronized (recebidos) {
                recebidos.add(new Recebido(troca.getRequestURI().getPath(),
                        troca.getRequestHeaders().getFirst("Content-Type"), corpo));
            }
            byte[] saida = resposta.apply(corpo).getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/soap+xml; charset=utf-8");
            troca.sendResponseHeaders(200, saida.length);
            troca.getResponseBody().write(saida);
            troca.close();
        });
        servidor.setExecutor(threads);
        servidor.start();
    }

    public URI endereco() {
        return URI.create("http://localhost:" + servidor.getAddress().getPort() + "/ws/servico.asmx");
    }

    public List<Recebido> recebidos() {
        synchronized (recebidos) {
            return List.copyOf(recebidos);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
        threads.shutdownNow();
    }
}
