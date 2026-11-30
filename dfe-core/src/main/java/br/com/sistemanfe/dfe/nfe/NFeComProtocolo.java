package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;

/**
 * Um {@code <nfeProc>} lido de arquivo: a nota e o protocolo dela. É o ponto de partida dos eventos (cancelamento
 * e carta de correção), que precisam da chave, do ambiente e do número do protocolo.
 */
public record NFeComProtocolo(NFeAssinada nfe, ProtocoloNFe protocolo) {

    /**
     * @throws DfeException se não for um {@code nfeProc} com {@code NFe} assinada e {@code protNFe} da mesma nota
     */
    public static NFeComProtocolo ler(String xml) {
        Element raiz = Xml.ler(Xml.semDeclaracao(xml)).getDocumentElement();
        if (!"nfeProc".equals(raiz.getLocalName()) || !Xml.NS_NFE.equals(raiz.getNamespaceURI())) {
            throw new DfeException("O XML não é uma NF-e processada (<nfeProc>): a raiz é <" + raiz.getNodeName()
                    + ">. Use o arquivo <chave>-procNFe.xml.");
        }
        Element nfe = Xml.filho(raiz, "NFe");
        Element prot = Xml.filho(raiz, "protNFe");
        if (nfe == null || prot == null) {
            throw new DfeException("nfeProc sem NFe ou sem protNFe.");
        }
        NFeAssinada assinada = NFeAssinada.ler(Xml.paraTexto(nfe));
        ProtocoloNFe protocolo = ProtocoloNFe.ler(prot);
        if (!assinada.chave().equals(protocolo.chave())) {
            throw new DfeException("O protocolo do nfeProc é da nota " + protocolo.chave() + ", não da "
                    + assinada.chave() + ".");
        }
        return new NFeComProtocolo(assinada, protocolo);
    }
}
