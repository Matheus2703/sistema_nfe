package br.com.sistemanfe.danfe;

import com.google.zxing.oned.Code128Writer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Desenho de uma página do DANFE com coordenadas em milímetros a partir do canto superior esquerdo (como no
 * leiaute do MOC), sobre o {@link PDPageContentStream} do PDFBox, que conta em pontos a partir de baixo.
 */
final class Desenho implements AutoCloseable {

    static final PDFont NORMAL = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    static final PDFont NEGRITO = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    enum Alinhamento { ESQUERDA, CENTRO, DIREITA }

    static final float TAMANHO_ROTULO = 5f;
    private static final float LINHA = 0.5f;
    private static final float PONTOS_POR_MM = 72f / 25.4f;

    private final PDPageContentStream cs;
    private final float alturaPagina;

    Desenho(PDDocument doc, PDPage pagina) {
        try {
            this.cs = new PDPageContentStream(doc, pagina);
            this.cs.setLineWidth(LINHA);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        this.alturaPagina = pagina.getMediaBox().getHeight();
    }

    static float pt(float mm) {
        return mm * PONTOS_POR_MM;
    }

    private float yPdf(float yMm) {
        return alturaPagina - pt(yMm);
    }

    /** Largura do texto, em mm. */
    static float largura(String texto, PDFont fonte, float tamanho) {
        try {
            return fonte.getStringWidth(limpar(texto, fonte)) / 1000f * tamanho / PONTOS_POR_MM;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Troca por {@code ?} o que a fonte padrão (WinAnsi) não sabe desenhar, e quebras de linha por espaço: o PDFBox
     * lançaria exceção.
     */
    static String limpar(String texto, PDFont fonte) {
        if (texto == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') {
                sb.append(' ');
                continue;
            }
            try {
                fonte.encode(String.valueOf(c));
                sb.append(c);
            } catch (IOException | IllegalArgumentException e) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    void retangulo(float x, float y, float w, float h) {
        try {
            cs.addRect(pt(x), yPdf(y + h), pt(w), pt(h));
            cs.stroke();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void retanguloCheio(float x, float y, float w, float h) {
        try {
            cs.addRect(pt(x), yPdf(y + h), pt(w), pt(h));
            cs.fill();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void linha(float x1, float y1, float x2, float y2) {
        try {
            cs.moveTo(pt(x1), yPdf(y1));
            cs.lineTo(pt(x2), yPdf(y2));
            cs.stroke();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void linhaTracejada(float x1, float y, float x2) {
        try {
            cs.setLineDashPattern(new float[]{3f, 2f}, 0);
            linha(x1, y, x2, y);
            cs.setLineDashPattern(new float[]{}, 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Texto com a linha de base em {@code y}. */
    void texto(float x, float y, String texto, PDFont fonte, float tamanho) {
        try {
            cs.beginText();
            cs.setFont(fonte, tamanho);
            cs.newLineAtOffset(pt(x), yPdf(y));
            cs.showText(limpar(texto, fonte));
            cs.endText();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Texto alinhado dentro de {@code [x, x + w]}, diminuindo a fonte (até 4 pt) e cortando se não couber. */
    void texto(float x, float y, float w, String texto, PDFont fonte, float tamanho, Alinhamento alinhamento) {
        String t = limpar(texto, fonte);
        float tam = tamanho;
        while (tam > 4f && largura(t, fonte, tam) > w) {
            tam -= 0.25f;
        }
        while (!t.isEmpty() && largura(t, fonte, tam) > w) {
            t = t.substring(0, t.length() - 1);
        }
        float lt = largura(t, fonte, tam);
        float xi = switch (alinhamento) {
            case ESQUERDA -> x;
            case CENTRO -> x + (w - lt) / 2;
            case DIREITA -> x + w - lt;
        };
        texto(xi, y, t, fonte, tam);
    }

    /** Caixa com rótulo pequeno em cima e valor embaixo, como os campos do DANFE. */
    void campo(float x, float y, float w, float h, String rotulo, String valor, Alinhamento alinhamento,
               float tamanho) {
        retangulo(x, y, w, h);
        texto(x + 0.8f, y + 2.1f, w - 1.6f, rotulo, NORMAL, TAMANHO_ROTULO, Alinhamento.ESQUERDA);
        if (valor != null && !valor.isEmpty()) {
            texto(x + 0.8f, y + h - 1.4f, w - 1.6f, valor, NEGRITO, tamanho, alinhamento);
        }
    }

    void campo(float x, float y, float w, float h, String rotulo, String valor) {
        campo(x, y, w, h, rotulo, valor, Alinhamento.ESQUERDA, 7.5f);
    }

    /** Título de seção (ex.: "DESTINATÁRIO / REMETENTE"). */
    void titulo(float x, float y, String texto) {
        texto(x, y + 2.6f, texto, NEGRITO, 6f);
    }

    /**
     * Quebra o texto em linhas que cabem em {@code w} mm. Palavras maiores que a largura são cortadas.
     */
    static List<String> quebrar(String texto, PDFont fonte, float tamanho, float w) {
        List<String> linhas = new ArrayList<>();
        String t = limpar(texto, fonte).strip();
        if (t.isEmpty()) {
            return linhas;
        }
        StringBuilder atual = new StringBuilder();
        for (String palavra : t.split(" +")) {
            String tentativa = atual.isEmpty() ? palavra : atual + " " + palavra;
            if (largura(tentativa, fonte, tamanho) <= w) {
                atual.setLength(0);
                atual.append(tentativa);
                continue;
            }
            if (!atual.isEmpty()) {
                linhas.add(atual.toString());
                atual.setLength(0);
            }
            String resto = palavra;
            while (largura(resto, fonte, tamanho) > w) {
                int n = resto.length() - 1;
                while (n > 1 && largura(resto.substring(0, n), fonte, tamanho) > w) {
                    n--;
                }
                linhas.add(resto.substring(0, n));
                resto = resto.substring(n);
            }
            atual.append(resto);
        }
        if (!atual.isEmpty()) {
            linhas.add(atual.toString());
        }
        return linhas;
    }

    /**
     * Desenha texto quebrado em linhas a partir de {@code y} (topo), sem passar de {@code maxLinhas}; se sobrar
     * texto, a última linha termina em "...".
     */
    void paragrafo(float x, float y, float w, String texto, PDFont fonte, float tamanho, float entreLinhas,
                   int maxLinhas, Alinhamento alinhamento) {
        List<String> linhas = quebrar(texto, fonte, tamanho, w);
        for (int i = 0; i < linhas.size() && i < maxLinhas; i++) {
            String l = linhas.get(i);
            if (i == maxLinhas - 1 && linhas.size() > maxLinhas) {
                l = l + "...";
            }
            texto(x, y + tamanho / PONTOS_POR_MM + i * entreLinhas, w, l, fonte, tamanho, alinhamento);
        }
    }

    /** Código de barras Code128 (o ZXing escolhe o conjunto C para a chave, só dígitos). */
    void codigoDeBarras(float x, float y, float w, float h, String conteudo) {
        boolean[] modulos = new Code128Writer().encode(conteudo);
        float modulo = w / modulos.length;
        int i = 0;
        while (i < modulos.length) {
            if (!modulos[i]) {
                i++;
                continue;
            }
            int inicio = i;
            while (i < modulos.length && modulos[i]) {
                i++;
            }
            retanguloCheio(x + inicio * modulo, y, (i - inicio) * modulo, h);
        }
    }

    /** Marca d'água em diagonal, cinza e transparente (ex.: "SEM VALOR FISCAL"). */
    void marcaDagua(float xCentro, float yCentro, String texto, float tamanho) {
        try {
            PDExtendedGraphicsState transparente = new PDExtendedGraphicsState();
            transparente.setNonStrokingAlphaConstant(0.18f);
            cs.saveGraphicsState();
            cs.setGraphicsStateParameters(transparente);
            cs.setNonStrokingColor(0.3f, 0.3f, 0.3f);
            float lt = pt(largura(texto, NEGRITO, tamanho));
            cs.beginText();
            cs.setFont(NEGRITO, tamanho);
            Matrix m = Matrix.getRotateInstance(Math.toRadians(30), pt(xCentro), yPdf(yCentro));
            m.translate(-lt / 2, -tamanho / 3);
            cs.setTextMatrix(m);
            cs.showText(limpar(texto, NEGRITO));
            cs.endText();
            cs.restoreGraphicsState();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        try {
            cs.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
