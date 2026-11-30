package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.PedidoInutilizacao;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.ConferenciaAssinatura;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.teste.SefazFalsaHttp;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InutilizacaoNumeracaoTest {

    private static final char[] SENHA = "teste".toCharArray();
    private static final String CNPJ = NotasDeTeste.CNPJ_EMITENTE;
    private static final String JUSTIFICATIVA = "Numeracao pulada por falha no sistema de testes";

    private static CertificadoA1 certificado;

    @BeforeAll
    static void certificado() {
        certificado = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                CNPJ, null, 30).comoPfx(SENHA), SENHA);
    }

    private static PedidoInutilizacao pedido(int inicio, int fim) {
        return PedidoInutilizacao.assinar(Ambiente.HOMOLOGACAO, UF.RS, CNPJ, ModeloDocumento.NFE, 26, 1, inicio,
                fim, JUSTIFICATIVA, certificado);
    }

    @Test
    void pedidoNoLeiauteDaSefazEAssinado() throws Exception {
        PedidoInutilizacao p = pedido(5, 7);

        assertThat(p.id()).isEqualTo("ID4326" + CNPJ + "55001000000005000000007");
        assertThat(p.xml()).startsWith("<inutNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                        + "<infInut Id=\"" + p.id() + "\"><tpAmb>2</tpAmb><xServ>INUTILIZAR</xServ><cUF>43</cUF>"
                        + "<ano>26</ano><CNPJ>" + CNPJ + "</CNPJ><mod>55</mod><serie>1</serie><nNFIni>5</nNFIni>"
                        + "<nNFFin>7</nNFFin><xJust>" + JUSTIFICATIVA + "</xJust></infInut><Signature ")
                .endsWith("</Signature></inutNFe>");
        assertThat(ConferenciaAssinatura.confere(p.xml(), certificado.certificado().getPublicKey())).isTrue();
    }

    @Test
    void faixaOuJustificativaInvalidas() {
        assertThatThrownBy(() -> pedido(7, 5)).isInstanceOf(DfeException.class).hasMessageContaining("7 a 5");
        assertThatThrownBy(() -> PedidoInutilizacao.assinar(Ambiente.HOMOLOGACAO, UF.RS, CNPJ, ModeloDocumento.NFE,
                26, 1, 1, 1, "curta", certificado)).hasMessageContaining("15 a 255");
        assertThatThrownBy(() -> PedidoInutilizacao.assinar(Ambiente.HOMOLOGACAO, UF.RS,
                NotasDeTeste.CNPJ_DESTINATARIO, ModeloDocumento.NFE, 26, 1, 1, 1, JUSTIFICATIVA, certificado))
                .hasMessageContaining(NotasDeTeste.CNPJ_DESTINATARIO);
    }

    @Test
    void homologadaGeraOProcInut() {
        PedidoInutilizacao p = pedido(2, 2);
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(corpo -> RespostasSefaz.inutilizacao("102",
                "Inutilizacao de numero homologado", CNPJ, 1, 2, 2))) {
            ClienteSefaz cliente = ClienteSefaz.para(certificado).proxy(null).construir();

            RetornoInutilizacao r = new InutilizacaoNumeracao(cliente, CatalogoWebServices.fixo(sefaz.endereco()))
                    .inutilizar(p);

            assertThat(r.homologada()).isTrue();
            assertThat(r.nProt()).isEqualTo(RespostasSefaz.NPROT_EVENTO);
            assertThat(r.procInutNFe()).startsWith("<ProcInutNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" "
                    + "versao=\"4.00\">" + p.xml() + "<retInutNFe");
            assertThat(sefaz.recebidos().get(0).contentType())
                    .contains("action=\"" + ServicoSefaz.INUTILIZACAO.soapAction() + "\"");
            assertThat(sefaz.recebidos().get(0).corpo()).contains("NFeInutilizacao4\"><inutNFe ");
        }
    }

    @Test
    void rejeitadaNaoTemProcInut() {
        PedidoInutilizacao p = pedido(1, 1);
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(corpo -> RespostasSefaz.inutilizacao("241",
                "Rejeicao: Um numero da faixa ja foi utilizado", CNPJ, 1, 1, 1))) {
            ClienteSefaz cliente = ClienteSefaz.para(certificado).proxy(null).construir();

            RetornoInutilizacao r = new InutilizacaoNumeracao(cliente, CatalogoWebServices.fixo(sefaz.endereco()))
                    .inutilizar(p);

            assertThat(r.homologada()).isFalse();
            assertThat(r.cStat()).isEqualTo("241");
            assertThat(r.procInutNFe()).isNull();
        }
    }

    @Test
    void enderecoDaInutilizacaoNaHomologacaoDoRs() {
        assertThat(CatalogoWebServices.padrao().endereco(UF.RS, ModeloDocumento.NFE, Ambiente.HOMOLOGACAO,
                ServicoSefaz.INUTILIZACAO))
                .hasToString("https://nfe-homologacao.sefazrs.rs.gov.br/ws/nfeinutilizacao/nfeinutilizacao4.asmx");
    }
}
