package br.com.sistemanfe.danfe.email;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Servidor SMTP mínimo (sem TLS nem autenticação) que guarda o que recebe, para os testes. */
final class SmtpFalso implements AutoCloseable {

    /** Uma mensagem recebida: remetente, destinatários e o conteúdo bruto (cabeçalhos + corpo). */
    record Recebida(String de, List<String> para, String conteudo) {
    }

    private final ServerSocket servidor;
    private final Thread thread;
    private final List<Recebida> recebidas = new ArrayList<>();

    SmtpFalso() {
        try {
            servidor = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        thread = new Thread(this::atender, "smtp-falso");
        thread.setDaemon(true);
        thread.start();
    }

    int porta() {
        return servidor.getLocalPort();
    }

    List<Recebida> recebidas() {
        synchronized (recebidas) {
            return List.copyOf(recebidas);
        }
    }

    private void atender() {
        while (!servidor.isClosed()) {
            try (Socket s = servidor.accept()) {
                conversar(s);
            } catch (IOException e) {
                return;
            }
        }
    }

    private void conversar(Socket s) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
        responder(out, "220 smtp-falso pronto");
        String de = null;
        List<String> para = new ArrayList<>();
        String linha;
        while ((linha = in.readLine()) != null) {
            String comando = linha.toUpperCase();
            if (comando.startsWith("EHLO") || comando.startsWith("HELO")) {
                responder(out, "250 smtp-falso");
            } else if (comando.startsWith("MAIL FROM:")) {
                de = linha.substring(10).strip();
                responder(out, "250 OK");
            } else if (comando.startsWith("RCPT TO:")) {
                para.add(linha.substring(8).strip());
                responder(out, "250 OK");
            } else if (comando.equals("DATA")) {
                responder(out, "354 termine com .");
                StringBuilder conteudo = new StringBuilder();
                while ((linha = in.readLine()) != null && !linha.equals(".")) {
                    conteudo.append(linha.startsWith("..") ? linha.substring(1) : linha).append("\r\n");
                }
                synchronized (recebidas) {
                    recebidas.add(new Recebida(de, List.copyOf(para), conteudo.toString()));
                }
                responder(out, "250 recebida");
            } else if (comando.equals("QUIT")) {
                responder(out, "221 tchau");
                return;
            } else {
                responder(out, "250 OK");
            }
        }
    }

    private static void responder(Writer out, String texto) throws IOException {
        out.write(texto + "\r\n");
        out.flush();
    }

    @Override
    public void close() {
        try {
            servidor.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
