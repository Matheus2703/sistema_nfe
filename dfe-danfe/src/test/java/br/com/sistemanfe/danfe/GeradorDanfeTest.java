package br.com.sistemanfe.danfe;

import br.com.sistemanfe.dfe.comum.Ambiente;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.oned.Code128Reader;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GeradorDanfeTest {

    private static final float DPI = 300f;

    private static String texto(byte[] pdf) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static int paginas(byte[] pdf) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return doc.getNumberOfPages();
        }
    }

    @Test
    void danfeTemOsDadosDaNotaEOProtocolo() throws Exception {
        String xml = NotaExemplo.nfeProc(1, Ambiente.PRODUCAO);
        DadosDanfe d = LeitorNFeProc.ler(xml);

        String t = texto(GeradorDanfe.gerar(xml));

        assertThat(paginas(GeradorDanfe.gerar(xml))).isEqualTo(1);
        assertThat(t).contains("DANFE", "EMPRESA FICTÍCIA DE TESTE LTDA", "Nº 000.001.234", "SÉRIE 001",
                "FOLHA 1/1", Formato.chave(d.chave()), "11.222.333/0001-81", "123.456.789-09",
                NotaExemplo.NPROT + " - 30/11/2026 10:31:05", "VENDA DE MERCADORIA", "30/11/2026",
                "CAMISETA DE ALGODÃO", "61091000", "0102", "5102", "2,0000", "10,50", "21,00", "O/CSOSN",
                "9 - Sem Transporte", "90000-000", "(51) 3333-4444");
        assertThat(t).doesNotContain("SEM VALOR FISCAL", "CANCELADA");
    }

    @Test
    void homologacaoSaiSemValorFiscalECanceladaComMarca() throws Exception {
        String xml = NotaExemplo.nfeProc(1, Ambiente.HOMOLOGACAO);

        String t = texto(GeradorDanfe.gerar(LeitorNFeProc.ler(xml), true));

        assertThat(t).contains("SEM VALOR FISCAL", "CANCELADA", "AMBIENTE DE HOMOLOGAÇÃO");
    }

    @Test
    void codigoDeBarrasLidoPorUmLeitorEhAChave() throws Exception {
        String xml = NotaExemplo.nfeProc(1, Ambiente.PRODUCAO);
        String chave = LeitorNFeProc.ler(xml).chave();
        byte[] pdf = GeradorDanfe.gerar(xml);

        BufferedImage pagina;
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            pagina = new PDFRenderer(doc).renderImageWithDPI(0, DPI);
        }
        // Só o quadro do código de barras (x de 119 a 203 mm, y de 27 a 39 mm).
        BufferedImage quadro = pagina.getSubimage(px(119), px(27), px(84), px(12));
        int[] pixels = quadro.getRGB(0, 0, quadro.getWidth(), quadro.getHeight(), null, 0, quadro.getWidth());
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(quadro.getWidth(), quadro.getHeight(), pixels)));

        Result r = new Code128Reader().decode(bitmap, Map.of(DecodeHintType.TRY_HARDER, true,
                DecodeHintType.POSSIBLE_FORMATS, java.util.List.of(BarcodeFormat.CODE_128)));

        assertThat(r.getText()).isEqualTo(chave);
    }

    private static int px(float mm) {
        return Math.round(mm / 25.4f * DPI);
    }

    @Test
    void muitosItensContinuamNasFolhasSeguintesComOCabecalho() throws Exception {
        String xml = NotaExemplo.nfeProc(120, Ambiente.PRODUCAO);

        byte[] pdf = GeradorDanfe.gerar(xml);
        String t = texto(pdf);
        if (System.getProperty("danfe.saida") != null) {
            java.nio.file.Files.write(java.nio.file.Path.of(System.getProperty("danfe.saida")), pdf);
        }

        int total = paginas(pdf);
        assertThat(total).isGreaterThanOrEqualTo(3);
        assertThat(t).contains("FOLHA 1/" + total, "FOLHA " + total + "/" + total, "PRODUTO FICTICIO NUMERO 120",
                "PRODUTO FICTICIO NUMERO 2 ");
        // Cada item aparece uma vez só.
        assertThat(t.split("PRODUTO FICTICIO NUMERO 57\\b", -1)).hasSize(2);
    }

    @Test
    void textoComCaractereForaDaFonteNaoQuebraOPdf() throws Exception {
        String xml = NotaExemplo.nfeProc(1, Ambiente.PRODUCAO).replace("VENDA DE MERCADORIA", "VENDA – ESPECIAL ✓");

        assertThat(texto(GeradorDanfe.gerar(xml))).contains("VENDA");
    }
}
