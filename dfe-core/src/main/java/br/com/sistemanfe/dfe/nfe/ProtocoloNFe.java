package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.Xml;
import br.inf.portalfiscal.nfe.TProtNFe;
import org.w3c.dom.Element;

import java.util.Base64;
import java.util.Set;

/**
 * Protocolo de uma NF-e ({@code <protNFe>}): o resultado do processamento da nota pela Sefaz.
 *
 * <p>Vem no retorno da autorização ({@code retEnviNFe}) e da consulta protocolo ({@code retConsSitNFe}). O texto
 * original é guardado como veio, porque é ele que entra no {@code nfeProc}.
 *
 * @param chave     chave de acesso da nota ({@code chNFe})
 * @param cStat     situação da nota: 100 = autorizada, 110/301/302/303 = denegada, demais = rejeitada
 * @param nProt     número do protocolo (só existe para autorizada ou denegada)
 * @param dhRecbto  data e hora do processamento
 * @param digVal    {@code DigestValue} da nota que a Sefaz processou (Base64); só vem com protocolo
 * @param xml       {@code <protNFe>} exatamente como veio da Sefaz
 */
public record ProtocoloNFe(
        ChaveAcesso chave,
        String cStat,
        String xMotivo,
        String nProt,
        String dhRecbto,
        String digVal,
        String tpAmb,
        String xml) {

    /** 100 = autorizado o uso; 150 = autorizado fora de prazo. */
    private static final Set<String> AUTORIZADA = Set.of("100", "150");
    /** Uso denegado: a nota existe, com número consumido, mas não pode circular. */
    private static final Set<String> DENEGADA = Set.of("110", "301", "302", "303");

    /** Lê um elemento {@code <protNFe>} de qualquer retorno da Sefaz. */
    public static ProtocoloNFe ler(Element protNFe) {
        if (!"protNFe".equals(protNFe.getLocalName()) || !Xml.NS_NFE.equals(protNFe.getNamespaceURI())) {
            throw new DfeException("Elemento inesperado no lugar do protNFe: " + protNFe.getNodeName());
        }
        TProtNFe.InfProt inf = Xml.paraObjeto(protNFe, TProtNFe.class).getInfProt();
        if (inf == null || inf.getChNFe() == null) {
            throw new DfeException("protNFe sem infProt ou sem chave de acesso.");
        }
        return new ProtocoloNFe(ChaveAcesso.de(inf.getChNFe()), inf.getCStat(), inf.getXMotivo(), inf.getNProt(),
                inf.getDhRecbto(), inf.getDigVal() == null ? null : Base64.getEncoder().encodeToString(inf.getDigVal()),
                inf.getTpAmb(), Xml.paraTexto(protNFe));
    }

    /** 204: a nota já tinha sido recebida (duplicidade); o protocolo original se obtém pela consulta. */
    public boolean duplicidade() {
        return "204".equals(cStat);
    }

    public boolean autorizada() {
        return AUTORIZADA.contains(cStat);
    }

    public boolean denegada() {
        return DENEGADA.contains(cStat);
    }

    /** Nem autorizada nem denegada: a nota não existe para a Sefaz e pode ser corrigida e reenviada. */
    public boolean rejeitada() {
        return !autorizada() && !denegada();
    }

    @Override
    public String toString() {
        return "ProtocoloNFe[" + chave + ", " + cStat + " " + xMotivo + (nProt == null ? "" : ", nProt " + nProt) + "]";
    }
}
