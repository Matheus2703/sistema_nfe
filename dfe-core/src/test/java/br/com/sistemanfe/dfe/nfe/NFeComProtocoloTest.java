package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.xml.Xml;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NFeComProtocoloTest {

    @Test
    void leONfeProcGravadoPeloEmitir() {
        char[] senha = "teste".toCharArray();
        CertificadoA1 cert = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30).comoPfx(senha), senha);
        NFeAssinada nfe = NFeAssinada.assinar(MontadorNFe.montar(NotasDeTeste.nfeMinima()), cert);
        ProtocoloNFe prot = ProtocoloNFe.ler(Xml.ler(RespostasSefaz.protNFe(nfe.chave().valor(), nfe.digestValue(),
                "100", "Autorizado o uso da NF-e").replace("<protNFe ", "<protNFe xmlns=\"" + Xml.NS_NFE + "\" "))
                .getDocumentElement());
        String arquivo = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + NFeProcessada.montar(nfe, prot);

        NFeComProtocolo lida = NFeComProtocolo.ler(arquivo);

        assertThat(lida.nfe().chave()).isEqualTo(nfe.chave());
        assertThat(lida.nfe().digestValue()).isEqualTo(nfe.digestValue());
        assertThat(lida.protocolo().nProt()).isEqualTo(RespostasSefaz.NPROT);
        assertThat(lida.protocolo().autorizada()).isTrue();
        assertThatThrownBy(() -> NFeComProtocolo.ler(nfe.xml()))
                .isInstanceOf(DfeException.class).hasMessageContaining("procNFe");
    }
}
