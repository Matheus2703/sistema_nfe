package br.com.sistemanfe.dfe.evento;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;

import java.util.Set;

/**
 * Resultado do processamento de um evento ({@code <retEvento>}).
 *
 * <p>Códigos mais comuns: 135 registrado e vinculado à NF-e, 136 registrado sem vínculo, 155 cancelamento fora
 * de prazo homologado, 573 duplicidade de evento (já tinha sido registrado), 501 prazo de cancelamento
 * esgotado, 580 nota já cancelada.
 *
 * @param xml {@code <retEvento>} exatamente como veio da Sefaz (é ele que entra no {@code procEventoNFe})
 */
public record RetornoEvento(
        String cStat,
        String xMotivo,
        String tpAmb,
        String chNFe,
        String tpEvento,
        String nSeqEvento,
        String dhRegEvento,
        String nProt,
        String xml) {

    private static final Set<String> REGISTRADO = Set.of("135", "136", "155");
    public static final String DUPLICIDADE = "573";

    public static RetornoEvento ler(Element retEvento) {
        if (!"retEvento".equals(retEvento.getLocalName()) || !Xml.NS_NFE.equals(retEvento.getNamespaceURI())) {
            throw new DfeException("Elemento inesperado no lugar do retEvento: " + retEvento.getNodeName());
        }
        Element inf = Xml.filho(retEvento, "infEvento");
        if (inf == null) {
            throw new DfeException("retEvento sem infEvento.");
        }
        return new RetornoEvento(Xml.textoFilho(inf, "cStat"), Xml.textoFilho(inf, "xMotivo"),
                Xml.textoFilho(inf, "tpAmb"), Xml.textoFilho(inf, "chNFe"), Xml.textoFilho(inf, "tpEvento"),
                Xml.textoFilho(inf, "nSeqEvento"), Xml.textoFilho(inf, "dhRegEvento"), Xml.textoFilho(inf, "nProt"),
                Xml.paraTexto(retEvento));
    }

    /** O evento foi registrado (135, 136 ou 155) e tem protocolo. */
    public boolean registrado() {
        return REGISTRADO.contains(cStat);
    }

    /** 573: um evento com o mesmo tipo e sequência já estava registrado. */
    public boolean duplicidade() {
        return DUPLICIDADE.equals(cStat);
    }

    @Override
    public String toString() {
        return "RetornoEvento[" + tpEvento + " " + nSeqEvento + ", " + cStat + " " + xMotivo
                + (nProt == null ? "" : ", nProt " + nProt) + "]";
    }
}
