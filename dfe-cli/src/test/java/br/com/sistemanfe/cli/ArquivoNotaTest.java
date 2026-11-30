package br.com.sistemanfe.cli;

import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.DadosNFe;
import br.com.sistemanfe.dfe.nfe.IndicadorIEDestinatario;
import br.com.sistemanfe.dfe.nfe.MeioPagamento;
import br.com.sistemanfe.dfe.nfe.MontadorNFe;
import br.inf.portalfiscal.nfe.TNFe;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArquivoNotaTest {

    private static final Path EXEMPLO = Path.of("..", "docs", "nota-teste.exemplo.properties");
    private static final OffsetDateTime EMISSAO = OffsetDateTime.of(2026, 11, 30, 9, 0, 0, 0, ZoneOffset.ofHours(-3));
    /** CNPJ fictício (exemplo clássico de cálculo de dígito verificador). */
    private static final String CNPJ = "11222333000181";

    private static Properties exemplo() throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(EXEMPLO, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        p.setProperty("emitente.ie", "123/4567890");
        return p;
    }

    @Test
    void modeloDoDocsGeraUmaNotaQueOMontadorAceita() throws IOException {
        ArquivoNota arquivo = ArquivoNota.de(exemplo());

        DadosNFe dados = arquivo.dados(Ambiente.HOMOLOGACAO, 7, arquivo.serie(), EMISSAO, CNPJ);
        TNFe nfe = MontadorNFe.montar(dados);

        assertThat(dados.emitente().cnpj()).isEqualTo(CNPJ);
        assertThat(dados.emitente().inscricaoEstadual()).isEqualTo("1234567890");
        assertThat(dados.emitente().endereco().cep()).isEqualTo("90000000");
        assertThat(dados.destinatario().documento()).isEqualTo("12345678909");
        assertThat(dados.destinatario().indicadorIE()).isEqualTo(IndicadorIEDestinatario.NAO_CONTRIBUINTE);
        assertThat(dados.consumidorFinal()).isTrue();
        assertThat(dados.pagamentos()).singleElement().satisfies(p -> {
            assertThat(p.meio()).isEqualTo(MeioPagamento.DINHEIRO);
            assertThat(p.valor()).isEqualByComparingTo("10.00");
        });
        assertThat(nfe.getInfNFe().getIde().getNNF()).isEqualTo("7");
        assertThat(nfe.getInfNFe().getIde().getSerie()).isEqualTo("1");
        assertThat(nfe.getInfNFe().getIde().getTpAmb()).isEqualTo("2");
    }

    @Test
    void cnpjDoArquivoTemPrioridadeSobreODoCertificado() throws IOException {
        Properties p = exemplo();
        p.setProperty("emitente.cnpj", "11.444.777/0001-61");

        DadosNFe dados = ArquivoNota.de(p).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ);

        assertThat(dados.emitente().cnpj()).isEqualTo("11444777000161");
    }

    @Test
    void variosItensEPagamentoPeloTotalArredondado() throws IOException {
        Properties p = exemplo();
        p.setProperty("item.1.quantidade", "3");
        p.setProperty("item.1.valorUnitario", "0,333");
        p.setProperty("item.2.codigo", "P002");
        p.setProperty("item.2.descricao", "OUTRO PRODUTO");
        p.setProperty("item.2.ncm", "6109.10.00");
        p.setProperty("item.2.cfop", "5102");
        p.setProperty("item.2.unidade", "UN");
        p.setProperty("item.2.quantidade", "1.5");
        p.setProperty("item.2.valorUnitario", "2");
        p.setProperty("pagamento.meio", "transferencia");

        DadosNFe dados = ArquivoNota.de(p).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ);

        assertThat(dados.itens()).hasSize(2);
        assertThat(dados.itens().get(1).ncm()).isEqualTo("61091000");
        // 3 x 0,333 = 1,00 (arredondado) + 1,5 x 2 = 3,00
        assertThat(dados.pagamentos().get(0).valor()).isEqualByComparingTo(new BigDecimal("4.00"));
        assertThat(dados.pagamentos().get(0).meio()).isEqualTo(MeioPagamento.TRANSFERENCIA_BANCARIA);
        MontadorNFe.montar(dados);
    }

    @Test
    void campoObrigatorioVazioDizQualChaveFalta() throws IOException {
        Properties p = exemplo();
        p.setProperty("emitente.ie", "");

        assertThatThrownBy(() -> ArquivoNota.de(p).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("emitente.ie");
    }

    @Test
    void valoresInvalidosSaoRecusadosComONomeDaChave() throws IOException {
        Properties uf = exemplo();
        uf.setProperty("destinatario.uf", "XX");
        Properties quantidade = exemplo();
        quantidade.setProperty("item.1.quantidade", "um");
        Properties semItens = exemplo();
        semItens.remove("item.1.codigo");
        Properties semCnpj = exemplo();

        assertThatThrownBy(() -> ArquivoNota.de(uf).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ))
                .hasMessageContaining("destinatario.uf");
        assertThatThrownBy(() -> ArquivoNota.de(quantidade).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ))
                .hasMessageContaining("item.1.quantidade");
        assertThatThrownBy(() -> ArquivoNota.de(semItens).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ))
                .hasMessageContaining("pelo menos um item");
        assertThatThrownBy(() -> ArquivoNota.de(semCnpj).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, null))
                .hasMessageContaining("emitente.cnpj");
    }

    @Test
    void emitenteForaDoRsAindaEhLidoComAUfDoArquivo() throws IOException {
        Properties p = exemplo();
        p.setProperty("emitente.uf", "sc");

        assertThat(ArquivoNota.de(p).dados(Ambiente.HOMOLOGACAO, 1, 1, EMISSAO, CNPJ).emitente().endereco().uf())
                .isEqualTo(UF.SC);
    }
}
