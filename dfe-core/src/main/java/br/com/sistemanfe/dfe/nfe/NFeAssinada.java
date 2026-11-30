package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.assinatura.AssinadorXml;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.xml.Xml;
import br.inf.portalfiscal.nfe.TNFe;
import jakarta.xml.bind.JAXBElement;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.namespace.QName;

/**
 * NF-e com a {@code infNFe} assinada pelo certificado do emitente: o {@code <NFe>} que vai no lote e, depois da
 * autorização, no {@code nfeProc}.
 *
 * <p>O texto é guardado pronto: a assinatura vale para esses bytes, então a nota não deve ser remontada nem
 * reformatada depois de assinada.
 */
public final class NFeAssinada {

    private static final QName NFE = new QName(Xml.NS_NFE, "NFe");
    private static final int TAMANHO_RAIZ_CNPJ = 8;

    private final ChaveAcesso chave;
    private final Ambiente ambiente;
    private final String xml;

    private NFeAssinada(ChaveAcesso chave, Ambiente ambiente, String xml) {
        this.chave = chave;
        this.ambiente = ambiente;
        this.xml = xml;
    }

    /**
     * Assina a nota montada pelo {@link MontadorNFe}.
     *
     * @throws DfeException se o certificado não tiver CNPJ ou se a raiz do CNPJ do certificado for diferente da
     *                      do emitente (a Sefaz rejeitaria com o código 213)
     */
    public static NFeAssinada assinar(TNFe nfe, CertificadoA1 certificado) {
        String cnpjEmitente = nfe.getInfNFe().getEmit().getCNPJ();
        String cnpjCertificado = certificado.cnpj().orElseThrow(() -> new DfeException(
                "O certificado de " + certificado.nomeTitular() + " não tem CNPJ: a NF-e precisa ser assinada "
                        + "pelo e-CNPJ do emitente."));
        if (!raiz(cnpjCertificado).equals(raiz(cnpjEmitente))) {
            throw new DfeException("O certificado é do CNPJ " + cnpjCertificado + ", mas o emitente da nota é o "
                    + cnpjEmitente + ". A raiz do CNPJ (8 primeiros caracteres) precisa ser a mesma "
                    + "(rejeição 213).");
        }

        Document doc = Xml.paraDocumento(new JAXBElement<>(NFE, TNFe.class, nfe));
        Element infNFe = (Element) doc.getDocumentElement().getElementsByTagNameNS(Xml.NS_NFE, "infNFe").item(0);
        AssinadorXml.assinar(infNFe, certificado);
        return new NFeAssinada(ChaveAcesso.de(nfe.getInfNFe().getId().substring("NFe".length())),
                Ambiente.porCodigo(nfe.getInfNFe().getIde().getTpAmb()), Xml.paraTexto(doc));
    }

    /**
     * Relê uma NF-e já assinada (por exemplo, o arquivo gravado antes do envio), para reenviar ou montar o
     * {@code nfeProc} sem gerar nota nova. O texto é mantido exatamente como está.
     *
     * @throws DfeException se não for um {@code <NFe>} assinado com {@code infNFe} identificada
     */
    public static NFeAssinada ler(String xml) {
        String texto = xml.strip();
        if (texto.startsWith("﻿")) {
            texto = texto.substring(1);
        }
        if (texto.startsWith("<?xml")) {
            texto = texto.substring(texto.indexOf("?>") + 2).strip();
        }
        Element raiz = Xml.ler(texto).getDocumentElement();
        if (!"NFe".equals(raiz.getLocalName()) || !Xml.NS_NFE.equals(raiz.getNamespaceURI())) {
            throw new DfeException("O XML não é uma NF-e (<NFe>): a raiz é <" + raiz.getNodeName() + ">.");
        }
        Element infNFe = (Element) raiz.getElementsByTagNameNS(Xml.NS_NFE, "infNFe").item(0);
        if (infNFe == null || !infNFe.getAttribute("Id").startsWith("NFe")) {
            throw new DfeException("NF-e sem infNFe ou sem Id.");
        }
        if (raiz.getElementsByTagNameNS(Xml.NS_XMLDSIG, "Signature").getLength() != 1) {
            throw new DfeException("A NF-e não está assinada.");
        }
        NodeList tpAmb = infNFe.getElementsByTagNameNS(Xml.NS_NFE, "tpAmb");
        if (tpAmb.getLength() == 0) {
            throw new DfeException("NF-e sem tpAmb.");
        }
        return new NFeAssinada(ChaveAcesso.de(infNFe.getAttribute("Id").substring("NFe".length())),
                Ambiente.porCodigo(tpAmb.item(0).getTextContent().strip()), texto);
    }

    private static String raiz(String cnpj) {
        return cnpj.length() < TAMANHO_RAIZ_CNPJ ? cnpj : cnpj.substring(0, TAMANHO_RAIZ_CNPJ);
    }

    public ChaveAcesso chave() {
        return chave;
    }

    /** Ambiente da nota ({@code tpAmb}): o lote vai para o web service desse ambiente. */
    public Ambiente ambiente() {
        return ambiente;
    }

    /**
     * {@code DigestValue} da assinatura (Base64): a Sefaz devolve o mesmo valor no {@code digVal} do protocolo, o
     * que prova que o protocolo é desta versão da nota.
     */
    public String digestValue() {
        int ini = xml.indexOf("<DigestValue>");
        int fim = xml.indexOf("</DigestValue>");
        if (ini < 0 || fim < ini) {
            throw new DfeException("NF-e assinada sem DigestValue.");
        }
        return xml.substring(ini + "<DigestValue>".length(), fim).strip();
    }

    /** {@code <NFe xmlns="http://www.portalfiscal.inf.br/nfe">...<Signature>...</Signature></NFe>}. */
    public String xml() {
        return xml;
    }

    @Override
    public String toString() {
        return "NFeAssinada[" + chave + "]";
    }
}
