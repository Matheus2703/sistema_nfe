package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.evento.EventoNFe;
import br.com.sistemanfe.dfe.evento.RetornoEvento;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Envia um evento assinado ({@code NFeRecepcaoEvento4}), em lote de um evento.
 *
 * <p>O evento vai para o autorizador da UF da nota (no RS, a própria Sefaz RS, {@code cOrgao} 43).
 */
public final class RecepcaoEvento {

    static final String VERSAO = "1.00";
    private static final Pattern ID_LOTE = Pattern.compile("[0-9]{1,15}");

    private final ClienteSefaz cliente;
    private final CatalogoWebServices catalogo;

    public RecepcaoEvento(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this.cliente = cliente;
        this.catalogo = catalogo;
    }

    /** @param idLote número do lote (até 15 dígitos), controlado pelo emitente */
    public RetornoRecepcaoEvento enviar(String idLote, EventoNFe evento) {
        String lote = montarLote(idLote, evento);
        URI endereco = catalogo.endereco(evento.chave().uf(), evento.chave().modelo(), evento.ambiente(),
                ServicoSefaz.RECEPCAO_EVENTO);
        RetornoRecepcaoEvento r = lerRetorno(cliente.enviar(endereco, ServicoSefaz.RECEPCAO_EVENTO, lote));
        RetornoEvento re = r.retEvento();
        if (re != null && re.chNFe() != null && !re.chNFe().equals(evento.chave().valor())) {
            throw new DfeException("A Sefaz devolveu o resultado de um evento da nota " + re.chNFe()
                    + " para o lote do evento da nota " + evento.chave() + ".");
        }
        return r;
    }

    /** {@code <envEvento>} já validado no schema do tipo de evento. */
    static String montarLote(String idLote, EventoNFe evento) {
        if (idLote == null || !ID_LOTE.matcher(idLote).matches()) {
            throw new DfeException("idLote deve ter de 1 a 15 dígitos: " + idLote);
        }
        String xml = "<envEvento xmlns=\"" + Xml.NS_NFE + "\" versao=\"" + VERSAO + "\"><idLote>" + idLote
                + "</idLote>" + evento.xml() + "</envEvento>";
        ValidadorXsd.para(evento.tipo().schemaEnvio()).validarOuFalhar(xml);
        return xml;
    }

    static RetornoRecepcaoEvento lerRetorno(Element retorno) {
        if (!"retEnvEvento".equals(retorno.getLocalName())) {
            throw new DfeException("Retorno inesperado da recepção de evento: " + retorno.getNodeName());
        }
        Element retEvento = Xml.filho(retorno, "retEvento");
        return new RetornoRecepcaoEvento(Xml.textoFilho(retorno, "idLote"), Xml.textoFilho(retorno, "tpAmb"),
                Xml.textoFilho(retorno, "verAplic"), Xml.textoFilho(retorno, "cOrgao"),
                Xml.textoFilho(retorno, "cStat"), Xml.textoFilho(retorno, "xMotivo"),
                retEvento == null ? null : RetornoEvento.ler(retEvento), Xml.paraTexto(retorno));
    }
}
