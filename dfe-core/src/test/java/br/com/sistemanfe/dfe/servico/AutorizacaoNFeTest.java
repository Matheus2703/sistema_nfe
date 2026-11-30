package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.nfe.MontadorNFe;
import br.com.sistemanfe.dfe.nfe.NFeAssinada;
import br.com.sistemanfe.dfe.nfe.NFeProcessada;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.ConferenciaAssinatura;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.teste.SefazFalsaHttp;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.EnvelopeSoap;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AutorizacaoNFeTest {

    private static final char[] SENHA = "teste".toCharArray();

    private static CertificadoA1 certificado;
    private static NFeAssinada nfe;

    @BeforeAll
    static void assinarNota() {
        CertificadosDeTeste.Gerado gerado = CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30);
        certificado = CertificadoA1.carregar(gerado.comoPfx(SENHA), SENHA);
        nfe = NFeAssinada.assinar(MontadorNFe.montar(NotasDeTeste.nfeMinima()), certificado);
    }

    private static ClienteSefaz cliente() {
        return ClienteSefaz.para(certificado).proxy(null).construir();
    }

    private static String chave() {
        return nfe.chave().valor();
    }

    @Test
    void nfeAssinadaSabeOAmbiente() {
        assertThat(nfe.ambiente()).isEqualTo(Ambiente.HOMOLOGACAO);
    }

    @Test
    void enviaOLoteNoServicoDeAutorizacaoELeOProtocolo() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(
                corpo -> RespostasSefaz.autorizacao(chave(), nfe.digestValue(), "100", "Autorizado o uso da NF-e"))) {

            RetornoAutorizacao r = new AutorizacaoNFe(cliente(), CatalogoWebServices.fixo(sefaz.endereco()))
                    .autorizar("202611270001", nfe);

            assertThat(r.cStat()).isEqualTo("104");
            assertThat(r.loteProcessado()).isTrue();
            assertThat(r.autorizada()).isTrue();
            assertThat(r.protocolo().chave()).isEqualTo(nfe.chave());
            assertThat(r.protocolo().nProt()).isEqualTo(RespostasSefaz.NPROT);
            assertThat(r.protocolo().xml()).startsWith("<protNFe").contains("<nProt>" + RespostasSefaz.NPROT);
            assertThat(r.xmlRetorno()).startsWith("<retEnviNFe");

            SefazFalsaHttp.Recebido enviado = sefaz.recebidos().get(0);
            assertThat(enviado.contentType()).contains(
                    "action=\"http://www.portalfiscal.inf.br/nfe/wsdl/NFeAutorizacao4/nfeAutorizacaoLote\"");
            assertThat(enviado.corpo())
                    .contains("<nfeDadosMsg xmlns=\"http://www.portalfiscal.inf.br/nfe/wsdl/NFeAutorizacao4\">"
                            + "<enviNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                            + "<idLote>202611270001</idLote><indSinc>1</indSinc>")
                    .contains(nfe.xml());
        }
    }

    @Test
    void usaOEnderecoDaUfModeloEAmbienteDaNota() {
        var catalogo = CatalogoWebServices.padrao();

        assertThat(catalogo.endereco(nfe.chave().uf(), nfe.chave().modelo(), nfe.ambiente(),
                br.com.sistemanfe.dfe.ws.ServicoSefaz.AUTORIZACAO))
                .hasToString("https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeAutorizacao/NFeAutorizacao4.asmx");
    }

    @Test
    void nfeProcDaNotaAutorizadaPassaNoSchemaEMantemAAssinatura() throws Exception {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.autorizacao(chave(), nfe.digestValue(), "100", "Autorizado o uso da NF-e")));

        String nfeProc = NFeProcessada.montar(nfe, r.protocolo());

        assertThat(ValidadorXsd.para("procNFe_v4.00.xsd").validar(nfeProc)).isEmpty();
        assertThat(nfeProc)
                .startsWith("<nfeProc xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">" + nfe.xml()
                        + "<protNFe ")
                .endsWith("</protNFe></nfeProc>")
                .doesNotContain("<?xml", "ns2:", "xmlns:ns");
        assertThat(ConferenciaAssinatura.confere(nfeProc, certificado.certificado().getPublicKey())).isTrue();
    }

    @Test
    void notaRejeitadaTemProtocoloMasNaoTemNfeProc() {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.autorizacao(chave(), "209", "Rejeicao: IE do emitente invalida")));

        assertThat(r.loteProcessado()).isTrue();
        assertThat(r.autorizada()).isFalse();
        assertThat(r.protocolo().rejeitada()).isTrue();
        assertThat(r.protocolo().nProt()).isNull();
        assertThatThrownBy(() -> NFeProcessada.montar(nfe, r.protocolo()))
                .isInstanceOf(DfeException.class)
                .hasMessageContaining("209");
    }

    @Test
    void notaDenegadaTambemGeraNfeProc() {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.autorizacao(chave(), nfe.digestValue(), "302",
                        "Uso Denegado: Irregularidade fiscal do destinatario")));

        assertThat(r.protocolo().denegada()).isTrue();
        assertThat(r.autorizada()).isFalse();
        assertThat(ValidadorXsd.para("procNFe_v4.00.xsd").validar(NFeProcessada.montar(nfe, r.protocolo())))
                .isEmpty();
    }

    @Test
    void loteRecusadoNaoTemProtocolo() {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.loteRecusado("225", "Rejeicao: Falha no Schema XML da NFe")));

        assertThat(r.cStat()).isEqualTo("225");
        assertThat(r.protocolo()).isNull();
        assertThat(r.loteProcessado()).isFalse();
        assertThat(r.autorizada()).isFalse();
    }

    @Test
    void loteAssincronoDevolveORecibo() {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.loteRecebido("431000012345678")));

        assertThat(r.aguardandoProcessamento()).isTrue();
        assertThat(r.nRec()).isEqualTo("431000012345678");
        assertThat(r.protocolo()).isNull();
    }

    @Test
    void protocoloDeOutraNotaERecusado() {
        ChaveAcesso outra = ChaveAcesso.gerar(nfe.chave().uf(), YearMonth.of(2026, 11), NotasDeTeste.CNPJ_EMITENTE,
                nfe.chave().modelo(), 1, 43, nfe.chave().formaEmissao());
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(
                corpo -> RespostasSefaz.autorizacao(outra.valor(), "100", "Autorizado o uso da NF-e"))) {

            assertThatThrownBy(() -> new AutorizacaoNFe(cliente(), CatalogoWebServices.fixo(sefaz.endereco()))
                    .autorizar("1", nfe))
                    .isInstanceOf(DfeException.class)
                    .hasMessageContaining(outra.valor());
        }
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.autorizacao(outra.valor(), "100", "Autorizado o uso da NF-e")));
        assertThatThrownBy(() -> NFeProcessada.montar(nfe, r.protocolo()))
                .isInstanceOf(DfeException.class)
                .hasMessageContaining("protocolo é da nota");
    }

    @Test
    void protocoloDeOutraVersaoDaNotaNaoEntraNoNfeProc() {
        RetornoAutorizacao r = AutorizacaoNFe.lerRetorno(EnvelopeSoap.extrairRetorno(
                RespostasSefaz.autorizacao(chave(), RespostasSefaz.DIGVAL_FICTICIO, "100", "Autorizado o uso da NF-e")));

        assertThat(r.protocolo().digVal()).isEqualTo(RespostasSefaz.DIGVAL_FICTICIO);
        assertThatThrownBy(() -> NFeProcessada.montar(nfe, r.protocolo()))
                .isInstanceOf(DfeException.class)
                .hasMessageContaining("outra versão");
    }

    @Test
    void nfeRelidaDoArquivoMantemOsBytesAChaveEOAmbiente() {
        NFeAssinada relida = NFeAssinada.ler("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + nfe.xml() + "\n");

        assertThat(relida.xml()).isEqualTo(nfe.xml());
        assertThat(relida.chave()).isEqualTo(nfe.chave());
        assertThat(relida.ambiente()).isEqualTo(Ambiente.HOMOLOGACAO);
        assertThat(relida.digestValue()).isEqualTo(nfe.digestValue()).isNotBlank();
    }

    @Test
    void xmlSemAssinaturaNaoEhAceitoComoNFeAssinada() {
        String semAssinatura = nfe.xml().replaceAll("<Signature.*</Signature>", "");

        assertThatThrownBy(() -> NFeAssinada.ler(semAssinatura))
                .isInstanceOf(DfeException.class)
                .hasMessageContaining("não está assinada");
        assertThatThrownBy(() -> NFeAssinada.ler("<enviNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\"/>"))
                .isInstanceOf(DfeException.class)
                .hasMessageContaining("não é uma NF-e");
    }
}
