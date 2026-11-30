package br.com.sistemanfe.danfe;

import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.DadosNFe;
import br.com.sistemanfe.dfe.nfe.Destinatario;
import br.com.sistemanfe.dfe.nfe.Emitente;
import br.com.sistemanfe.dfe.nfe.Endereco;
import br.com.sistemanfe.dfe.nfe.IndicadorIEDestinatario;
import br.com.sistemanfe.dfe.nfe.IndicadorPresenca;
import br.com.sistemanfe.dfe.nfe.ItemNFe;
import br.com.sistemanfe.dfe.nfe.MeioPagamento;
import br.com.sistemanfe.dfe.nfe.MontadorNFe;
import br.com.sistemanfe.dfe.nfe.OrigemMercadoria;
import br.com.sistemanfe.dfe.nfe.Pagamento;
import br.com.sistemanfe.dfe.xml.Xml;
import br.inf.portalfiscal.nfe.TNFe;
import jakarta.xml.bind.JAXBElement;

import javax.xml.namespace.QName;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** {@code nfeProc} fictício para os testes (sem assinatura: o DANFE não precisa dela). */
final class NotaExemplo {

    static final String CNPJ = "11222333000181";
    static final String NPROT = "143260000012345";

    private NotaExemplo() {
    }

    static String nfeProc(int quantidadeItens, Ambiente ambiente) {
        Endereco endereco = new Endereco("RUA FICTICIA DE TESTE", "100", "SALA 2", "CENTRO", "4314902",
                "PORTO ALEGRE", UF.RS, "90000000", "5133334444");
        Emitente emitente = new Emitente(CNPJ, "EMPRESA FICTÍCIA DE TESTE LTDA", "LOJA DE TESTE", "1234567890",
                endereco);
        Destinatario dest = new Destinatario("12345678909", "CONSUMIDOR FICTICIO", endereco,
                IndicadorIEDestinatario.NAO_CONTRIBUINTE, null, null);
        List<ItemNFe> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 1; i <= quantidadeItens; i++) {
            String descricao = i == 1
                    ? "CAMISETA DE ALGODÃO PENTEADO COM ESTAMPA FRONTAL E COSTURA REFORÇADA NOS OMBROS, TAMANHO GG"
                    : "PRODUTO FICTICIO NUMERO " + i;
            ItemNFe item = new ItemNFe("P" + i, descricao, null, "61091000", "5102", "UN", new BigDecimal("2"),
                    new BigDecimal("10.50"), OrigemMercadoria.NACIONAL);
            itens.add(item);
            total = total.add(item.valorTotal());
        }
        DadosNFe dados = new DadosNFe(ambiente, "VENDA DE MERCADORIA", 1, 1234,
                OffsetDateTime.of(2026, 11, 30, 10, 30, 0, 0, ZoneOffset.ofHours(-3)), emitente, dest, itens,
                List.of(new Pagamento(MeioPagamento.DINHEIRO, total)), true, IndicadorPresenca.PRESENCIAL);
        TNFe nfe = MontadorNFe.montar(dados);
        String chave = nfe.getInfNFe().getId().substring(3);
        String xmlNFe = Xml.paraTexto(new JAXBElement<>(new QName(Xml.NS_NFE, "NFe"), TNFe.class, nfe));
        return "<nfeProc xmlns=\"" + Xml.NS_NFE + "\" versao=\"4.00\">" + xmlNFe
                + "<protNFe versao=\"4.00\"><infProt><tpAmb>" + ambiente.codigo() + "</tpAmb>"
                + "<verAplic>RS20261130</verAplic><chNFe>" + chave + "</chNFe>"
                + "<dhRecbto>2026-11-30T10:31:05-03:00</dhRecbto><nProt>" + NPROT + "</nProt>"
                + "<digVal>q2kbAMoVR0SLsXvG0Bo2mm/ilgw=</digVal><cStat>100</cStat>"
                + "<xMotivo>Autorizado o uso da NF-e</xMotivo></infProt></protNFe></nfeProc>";
    }
}
