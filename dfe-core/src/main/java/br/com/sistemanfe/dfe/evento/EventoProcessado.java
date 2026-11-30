package br.com.sistemanfe.dfe.evento;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;

/**
 * Evento processado ({@code <procEventoNFe>}): o evento assinado mais o {@code retEvento} da Sefaz. É o arquivo que
 * se guarda junto com o {@code nfeProc} da nota.
 *
 * @param xml {@code <procEventoNFe>} sem declaração {@code <?xml?>}
 */
public record EventoProcessado(EventoNFe evento, RetornoEvento retorno, String xml) {

    static final String VERSAO = "1.00";

    /**
     * Junta o evento enviado e o retorno da Sefaz.
     *
     * @throws DfeException se o retorno for de outro evento, se o evento não foi registrado ou se o resultado não
     *                      passar no schema do tipo de evento
     */
    public static EventoProcessado montar(EventoNFe evento, RetornoEvento retorno) {
        if (!evento.chave().valor().equals(retorno.chNFe())
                || !evento.tipo().codigo().equals(retorno.tpEvento())
                || !String.valueOf(evento.sequencia()).equals(retorno.nSeqEvento())) {
            throw new DfeException("O retorno é do evento " + retorno.tpEvento() + " " + retorno.nSeqEvento()
                    + " da nota " + retorno.chNFe() + ", não do " + evento.tipo().codigo() + " "
                    + evento.sequencia() + " da nota " + evento.chave() + ".");
        }
        if (!retorno.registrado()) {
            throw new DfeException("O evento não foi registrado (" + retorno.cStat() + " - " + retorno.xMotivo()
                    + "): não há procEventoNFe para guardar.");
        }
        String xml = "<procEventoNFe xmlns=\"" + Xml.NS_NFE + "\" versao=\"" + VERSAO + "\">" + evento.xml()
                + retorno.xml() + "</procEventoNFe>";
        ValidadorXsd.para(evento.tipo().schemaProcessado()).validarOuFalhar(xml);
        return new EventoProcessado(evento, retorno, xml);
    }

    /**
     * Lê um {@code procEventoNFe}: um arquivo gravado ou um dos que a consulta protocolo devolve. O texto é mantido
     * como veio.
     */
    public static EventoProcessado ler(String xml) {
        String texto = Xml.semDeclaracao(xml);
        Element raiz = Xml.ler(texto).getDocumentElement();
        if (!"procEventoNFe".equals(raiz.getLocalName()) || !Xml.NS_NFE.equals(raiz.getNamespaceURI())) {
            throw new DfeException("O XML não é um procEventoNFe: a raiz é <" + raiz.getNodeName() + ">.");
        }
        Element evento = Xml.filho(raiz, "evento");
        Element retEvento = Xml.filho(raiz, "retEvento");
        if (evento == null || retEvento == null) {
            throw new DfeException("procEventoNFe sem evento ou sem retEvento.");
        }
        return new EventoProcessado(EventoNFe.ler(Xml.paraTexto(evento), false), RetornoEvento.ler(retEvento), texto);
    }
}
