package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.nfe.LoteNFe;
import br.com.sistemanfe.dfe.nfe.NFeAssinada;
import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import br.com.sistemanfe.dfe.xml.Xml;
import br.inf.portalfiscal.nfe.TRetEnviNFe;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.net.URI;

/**
 * Envia uma NF-e assinada para autorização ({@code NFeAutorizacao4}), em lote síncrono de uma nota.
 *
 * <p>Se a Sefaz não responder a tempo ({@link br.com.sistemanfe.dfe.ws.SefazComunicacaoException#talvezProcessada()}),
 * a nota pode ter sido autorizada: consultar pela chave com {@link ConsultaProtocolo} antes de qualquer reenvio,
 * e nunca reenviar com outro número.
 */
public final class AutorizacaoNFe {

    private final ClienteSefaz cliente;
    private final CatalogoWebServices catalogo;

    public AutorizacaoNFe(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this.cliente = cliente;
        this.catalogo = catalogo;
    }

    /**
     * @param idLote número do lote (até 15 dígitos), controlado pelo emitente
     */
    public RetornoAutorizacao autorizar(String idLote, NFeAssinada nfe) {
        String lote = LoteNFe.montar(idLote, nfe);
        URI endereco = catalogo.endereco(nfe.chave().uf(), nfe.chave().modelo(), nfe.ambiente(),
                ServicoSefaz.AUTORIZACAO);
        Element retorno = cliente.enviar(endereco, ServicoSefaz.AUTORIZACAO, lote);
        RetornoAutorizacao r = lerRetorno(retorno);
        if (r.protocolo() != null && !r.protocolo().chave().equals(nfe.chave())) {
            throw new DfeException("A Sefaz devolveu o protocolo da nota " + r.protocolo().chave()
                    + " para o lote da nota " + nfe.chave() + ".");
        }
        return r;
    }

    static RetornoAutorizacao lerRetorno(Element retorno) {
        if (!"retEnviNFe".equals(retorno.getLocalName())) {
            throw new DfeException("Retorno inesperado da autorização: " + retorno.getNodeName());
        }
        TRetEnviNFe r = Xml.paraObjeto(retorno, TRetEnviNFe.class);
        Element protNFe = filho(retorno, "protNFe");
        String nRec = r.getInfRec() == null ? null : r.getInfRec().getNRec();
        return new RetornoAutorizacao(r.getCStat(), r.getXMotivo(), r.getTpAmb(), r.getCUF(), r.getVerAplic(),
                r.getDhRecbto(), nRec, protNFe == null ? null : ProtocoloNFe.ler(protNFe), Xml.paraTexto(retorno));
    }

    static Element filho(Element pai, String nomeLocal) {
        NodeList filhos = pai.getChildNodes();
        for (int i = 0; i < filhos.getLength(); i++) {
            Node n = filhos.item(i);
            if (n instanceof Element e && nomeLocal.equals(e.getLocalName()) && Xml.NS_NFE.equals(e.getNamespaceURI())) {
                return e;
            }
        }
        return null;
    }
}
