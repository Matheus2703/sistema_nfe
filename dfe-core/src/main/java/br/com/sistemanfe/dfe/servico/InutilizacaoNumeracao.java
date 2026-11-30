package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.nfe.PedidoInutilizacao;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;

import java.net.URI;

/**
 * Envia um pedido de inutilização ({@code NFeInutilizacao4}).
 *
 * <p>Não há consulta de inutilização: depois de um timeout, reenviar o mesmo pedido. Se ele já tinha sido
 * homologado, a Sefaz responde com uma rejeição de faixa já inutilizada (256 ou 563) em vez de 102.
 */
public final class InutilizacaoNumeracao {

    private final ClienteSefaz cliente;
    private final CatalogoWebServices catalogo;

    public InutilizacaoNumeracao(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this.cliente = cliente;
        this.catalogo = catalogo;
    }

    public RetornoInutilizacao inutilizar(PedidoInutilizacao pedido) {
        URI endereco = catalogo.endereco(pedido.uf(), pedido.modelo(), pedido.ambiente(), ServicoSefaz.INUTILIZACAO);
        return lerRetorno(pedido, cliente.enviar(endereco, ServicoSefaz.INUTILIZACAO, pedido.xml()));
    }

    static RetornoInutilizacao lerRetorno(PedidoInutilizacao pedido, Element retorno) {
        if (!"retInutNFe".equals(retorno.getLocalName())) {
            throw new DfeException("Retorno inesperado da inutilização: " + retorno.getNodeName());
        }
        Element inf = Xml.filho(retorno, "infInut");
        if (inf == null) {
            throw new DfeException("retInutNFe sem infInut.");
        }
        String cStat = Xml.textoFilho(inf, "cStat");
        String xml = Xml.paraTexto(retorno);
        String proc = null;
        if (RetornoInutilizacao.HOMOLOGADA.equals(cStat)) {
            try {
                proc = pedido.processado(xml);
            } catch (DfeException e) {
                throw new DfeException("A Sefaz HOMOLOGOU a inutilização (nProt " + Xml.textoFilho(inf, "nProt")
                        + "), mas o procInutNFe não pôde ser montado: " + e.getMessage() + "\nRetorno: " + xml, e);
            }
        }
        return new RetornoInutilizacao(cStat, Xml.textoFilho(inf, "xMotivo"), Xml.textoFilho(inf, "tpAmb"),
                Xml.textoFilho(inf, "verAplic"), Xml.textoFilho(inf, "dhRecbto"), Xml.textoFilho(inf, "nProt"),
                proc, xml);
    }
}
