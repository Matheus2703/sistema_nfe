package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.FormaEmissao;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.teste.SefazFalsaHttp;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.EnvelopeSoap;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class ConsultaProtocoloTest {

    private static final ChaveAcesso CHAVE = ChaveAcesso.gerar(UF.RS, YearMonth.of(2026, 11),
            NotasDeTeste.CNPJ_EMITENTE, ModeloDocumento.NFE, 1, 42, FormaEmissao.NORMAL);

    @Test
    void geraConsSitNFeNoFormatoDaSefaz() {
        String xml = ConsultaProtocolo.montarMensagem(CHAVE, Ambiente.HOMOLOGACAO);

        assertThat(xml).isEqualTo("<consSitNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                + "<tpAmb>2</tpAmb><xServ>CONSULTAR</xServ><chNFe>" + CHAVE.valor() + "</chNFe></consSitNFe>");
        assertThat(ValidadorXsd.para("consSitNFe_v4.00.xsd").validar(xml)).isEmpty();
    }

    @Test
    void consultaPelaChaveERecuperaOProtocolo() {
        CertificadoA1 cert = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30).comoPfx("x".toCharArray()), "x".toCharArray());
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(corpo -> RespostasSefaz.consultaAutorizada(CHAVE.valor()))) {
            ClienteSefaz cliente = ClienteSefaz.para(cert).proxy(null).construir();

            RetornoConsultaProtocolo r = new ConsultaProtocolo(cliente, CatalogoWebServices.fixo(sefaz.endereco()))
                    .consultar(CHAVE, Ambiente.HOMOLOGACAO);

            assertThat(r.autorizada()).isTrue();
            assertThat(r.chNFe()).isEqualTo(CHAVE.valor());
            assertThat(r.protocolo().nProt()).isEqualTo(RespostasSefaz.NPROT);
            assertThat(r.protocolo().xml()).startsWith("<protNFe");
            assertThat(sefaz.recebidos().get(0).contentType()).contains(
                    "action=\"http://www.portalfiscal.inf.br/nfe/wsdl/NFeConsultaProtocolo4/nfeConsultaNF\"");
            assertThat(sefaz.recebidos().get(0).corpo()).contains(
                    "<nfeDadosMsg xmlns=\"http://www.portalfiscal.inf.br/nfe/wsdl/NFeConsultaProtocolo4\">"
                            + "<consSitNFe ");
        }
    }

    @Test
    void notaQueNaoConstaNaSefaz() {
        RetornoConsultaProtocolo r = ConsultaProtocolo.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.consultaNaoConsta(CHAVE.valor())));

        assertThat(r.naoConsta()).isTrue();
        assertThat(r.autorizada()).isFalse();
        assertThat(r.protocolo()).isNull();
    }

    @Test
    void enderecoDaConsultaNaHomologacaoDoRs() {
        assertThat(CatalogoWebServices.padrao().endereco(CHAVE.uf(), CHAVE.modelo(), Ambiente.HOMOLOGACAO,
                ServicoSefaz.CONSULTA_PROTOCOLO))
                .hasToString("https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeConsulta/NfeConsulta4.asmx");
    }
}
