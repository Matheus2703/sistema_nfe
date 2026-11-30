package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;

/**
 * NF-e processada ({@code <nfeProc>}): a nota assinada mais o protocolo da Sefaz. É o arquivo que se guarda por 5
 * anos e se entrega ao destinatário.
 *
 * <p>A nota e o protocolo entram como texto, com os mesmos bytes que foram assinados (a nota pelo emitente, o
 * protocolo pela Sefaz).
 */
public final class NFeProcessada {

    static final String VERSAO = "4.00";
    static final String SCHEMA = "procNFe_v4.00.xsd";

    private NFeProcessada() {
    }

    /**
     * @return o {@code <nfeProc>} sem declaração {@code <?xml?>}, já validado em {@code procNFe_v4.00.xsd}
     * @throws DfeException se o protocolo for de outra nota ou de outra versão dela ({@code digVal}), se a nota
     *                      não foi autorizada (rejeitada não tem {@code nfeProc}) ou se o resultado não passar no
     *                      schema
     */
    public static String montar(NFeAssinada nfe, ProtocoloNFe protocolo) {
        if (!nfe.chave().equals(protocolo.chave())) {
            throw new DfeException("O protocolo é da nota " + protocolo.chave() + ", não da " + nfe.chave() + ".");
        }
        if (protocolo.rejeitada()) {
            throw new DfeException("A nota " + nfe.chave() + " não foi autorizada (" + protocolo.cStat() + " - "
                    + protocolo.xMotivo() + "): não há nfeProc para guardar.");
        }
        if (protocolo.digVal() != null && !protocolo.digVal().equals(nfe.digestValue())) {
            throw new DfeException("O protocolo " + protocolo.nProt() + " é de outra versão da nota " + nfe.chave()
                    + " (digVal " + protocolo.digVal() + ", a assinatura deste XML tem " + nfe.digestValue()
                    + "). Use o XML que foi enviado e autorizado.");
        }
        String xml = "<nfeProc xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"" + VERSAO + "\">"
                + nfe.xml() + protocolo.xml() + "</nfeProc>";
        ValidadorXsd.para(SCHEMA).validarOuFalhar(xml);
        return xml;
    }
}
