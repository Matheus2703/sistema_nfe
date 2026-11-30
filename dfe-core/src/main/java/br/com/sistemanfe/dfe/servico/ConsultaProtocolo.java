package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import br.com.sistemanfe.dfe.xml.Xml;
import br.inf.portalfiscal.nfe.conssit.ObjectFactory;
import br.inf.portalfiscal.nfe.conssit.TConsSitNFe;
import br.inf.portalfiscal.nfe.conssit.TRetConsSitNFe;
import org.w3c.dom.Element;

import java.net.URI;

/**
 * Consulta a situação de uma NF-e pela chave de acesso ({@code NFeConsultaProtocolo4}).
 *
 * <p>Serve para recuperar o protocolo depois de um timeout na autorização, de um lote assíncrono (103) ou de uma
 * rejeição 204 (duplicidade: a nota já tinha sido autorizada).
 */
public final class ConsultaProtocolo {

    static final String VERSAO = "4.00";
    static final String SCHEMA = "consSitNFe_v4.00.xsd";
    private static final ObjectFactory FABRICA = new ObjectFactory();

    private final ClienteSefaz cliente;
    private final CatalogoWebServices catalogo;

    public ConsultaProtocolo(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this.cliente = cliente;
        this.catalogo = catalogo;
    }

    public RetornoConsultaProtocolo consultar(ChaveAcesso chave, Ambiente ambiente) {
        String mensagem = montarMensagem(chave, ambiente);
        URI endereco = catalogo.endereco(chave.uf(), chave.modelo(), ambiente, ServicoSefaz.CONSULTA_PROTOCOLO);
        return lerRetorno(cliente.enviar(endereco, ServicoSefaz.CONSULTA_PROTOCOLO, mensagem));
    }

    /** XML {@code <consSitNFe>} já validado contra o schema. */
    static String montarMensagem(ChaveAcesso chave, Ambiente ambiente) {
        TConsSitNFe cons = new TConsSitNFe();
        cons.setVersao(VERSAO);
        cons.setTpAmb(ambiente.codigo());
        cons.setXServ("CONSULTAR");
        cons.setChNFe(chave.valor());
        String xml = Xml.paraTexto(FABRICA.createConsSitNFe(cons));
        ValidadorXsd.para(SCHEMA).validarOuFalhar(xml);
        return xml;
    }

    static RetornoConsultaProtocolo lerRetorno(Element retorno) {
        if (!"retConsSitNFe".equals(retorno.getLocalName())) {
            throw new DfeException("Retorno inesperado da consulta protocolo: " + retorno.getNodeName());
        }
        TRetConsSitNFe r = Xml.paraObjeto(retorno, TRetConsSitNFe.class);
        Element protNFe = AutorizacaoNFe.filho(retorno, "protNFe");
        return new RetornoConsultaProtocolo(r.getCStat(), r.getXMotivo(), r.getTpAmb(), r.getCUF(), r.getVerAplic(),
                r.getDhRecbto(), r.getChNFe(), protNFe == null ? null : ProtocoloNFe.ler(protNFe),
                Xml.filhos(retorno, "procEventoNFe").stream().map(Xml::paraTexto).toList(),
                Xml.paraTexto(retorno));
    }
}
