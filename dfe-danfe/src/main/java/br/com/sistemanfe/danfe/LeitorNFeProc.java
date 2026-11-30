package br.com.sistemanfe.danfe;

import br.com.sistemanfe.danfe.DadosDanfe.Duplicata;
import br.com.sistemanfe.danfe.DadosDanfe.Item;
import br.com.sistemanfe.danfe.DadosDanfe.Participante;
import br.com.sistemanfe.danfe.DadosDanfe.Totais;
import br.com.sistemanfe.danfe.DadosDanfe.Transporte;
import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê do {@code nfeProc} (ou de uma {@code NFe} sem protocolo) os dados que o DANFE mostra.
 *
 * <p>Lê o DOM direto, sem as classes JAXB: o ICMS tem mais de vinte variantes ({@code ICMS00}, {@code ICMSSN102}...)
 * com os mesmos nomes de campo, e pelo DOM basta pegar o único filho do grupo {@code ICMS}.
 */
public final class LeitorNFeProc {

    private LeitorNFeProc() {
    }

    public static DadosDanfe ler(String xml) {
        Element raiz = Xml.ler(Xml.semDeclaracao(xml)).getDocumentElement();
        Element nfe;
        Element infProt = null;
        if ("nfeProc".equals(raiz.getLocalName())) {
            nfe = filho(raiz, "NFe");
            Element prot = filho(raiz, "protNFe");
            infProt = prot == null ? null : filho(prot, "infProt");
        } else if ("NFe".equals(raiz.getLocalName())) {
            nfe = raiz;
        } else {
            throw new DfeException("O XML não é uma NF-e (<nfeProc> ou <NFe>): a raiz é <" + raiz.getNodeName() + ">.");
        }
        Element inf = nfe == null ? null : filho(nfe, "infNFe");
        if (inf == null || !inf.getAttribute("Id").startsWith("NFe")) {
            throw new DfeException("NF-e sem infNFe ou sem Id.");
        }
        Element ide = filho(inf, "ide");
        Element emit = filho(inf, "emit");
        Element dest = filho(inf, "dest");
        Element infAdic = filho(inf, "infAdic");

        List<Item> itens = new ArrayList<>();
        for (Element det : Xml.filhos(inf, "det")) {
            itens.add(item(det));
        }
        String crt = texto(emit, "CRT");
        return new DadosDanfe(
                inf.getAttribute("Id").substring(3),
                texto(ide, "nNF"),
                texto(ide, "serie"),
                texto(ide, "tpNF"),
                texto(ide, "tpAmb"),
                texto(ide, "natOp"),
                texto(ide, "dhEmi"),
                texto(ide, "dhSaiEnt"),
                participante(emit, "enderEmit"),
                dest == null ? null : participante(dest, "enderDest"),
                infProt == null ? null : texto(infProt, "nProt"),
                infProt == null ? null : texto(infProt, "dhRecbto"),
                totais(filho(filho(inf, "total"), "ICMSTot")),
                transporte(filho(inf, "transp")),
                duplicatas(filho(inf, "cobr")),
                itens,
                texto(infAdic, "infCpl"),
                texto(infAdic, "infAdFisco"),
                "1".equals(crt) || "4".equals(crt));
    }

    private static Participante participante(Element p, String nomeEndereco) {
        Element end = filho(p, nomeEndereco);
        String documento = primeiro(texto(p, "CNPJ"), texto(p, "CPF"), texto(p, "idEstrangeiro"));
        return new Participante(texto(p, "xNome"), texto(p, "xFant"), documento, texto(p, "IE"), texto(p, "IEST"),
                texto(end, "xLgr"), texto(end, "nro"), texto(end, "xCpl"), texto(end, "xBairro"), texto(end, "xMun"),
                texto(end, "UF"), texto(end, "CEP"), texto(end, "fone"));
    }

    private static Item item(Element det) {
        Element prod = filho(det, "prod");
        Element imposto = filho(det, "imposto");
        Element icms = primeiroFilho(filho(imposto, "ICMS"));
        Element ipi = filho(filho(imposto, "IPI"), "IPITrib");
        String cst = icms == null ? null
                : (texto(icms, "orig") == null ? "" : texto(icms, "orig")) + primeiro(texto(icms, "CSOSN"),
                texto(icms, "CST"));
        return new Item(texto(prod, "cProd"), texto(prod, "xProd"), texto(prod, "NCM"), cst, texto(prod, "CFOP"),
                texto(prod, "uCom"), texto(prod, "qCom"), texto(prod, "vUnCom"), texto(prod, "vProd"),
                texto(icms, "vBC"), texto(icms, "vICMS"), texto(ipi, "vIPI"), texto(icms, "pICMS"),
                texto(ipi, "pIPI"), texto(det, "infAdProd"));
    }

    private static Totais totais(Element t) {
        return new Totais(texto(t, "vBC"), texto(t, "vICMS"), texto(t, "vBCST"), texto(t, "vST"), texto(t, "vII"),
                texto(t, "vICMSUFRemet"), texto(t, "vFCPUFDest"), texto(t, "vPIS"), texto(t, "vProd"),
                texto(t, "vFrete"), texto(t, "vSeg"), texto(t, "vDesc"), texto(t, "vOutro"), texto(t, "vIPI"),
                texto(t, "vICMSUFDest"), texto(t, "vTotTrib"), texto(t, "vCOFINS"), texto(t, "vNF"));
    }

    private static Transporte transporte(Element transp) {
        Element t = filho(transp, "transporta");
        Participante transportador = t == null ? null : new Participante(texto(t, "xNome"), null,
                primeiro(texto(t, "CNPJ"), texto(t, "CPF")), texto(t, "IE"), null, texto(t, "xEnder"), null, null,
                null, texto(t, "xMun"), texto(t, "UF"), null, null);
        Element veiculo = filho(transp, "veicTransp");
        List<Element> volumes = transp == null ? List.of() : Xml.filhos(transp, "vol");
        Element primeiro = volumes.isEmpty() ? null : volumes.get(0);
        return new Transporte(texto(transp, "modFrete"), transportador, texto(veiculo, "placa"),
                texto(veiculo, "UF"), texto(veiculo, "RNTC"), soma(volumes, "qVol"), texto(primeiro, "esp"),
                texto(primeiro, "marca"), texto(primeiro, "nVol"), soma(volumes, "pesoB"), soma(volumes, "pesoL"));
    }

    private static List<Duplicata> duplicatas(Element cobr) {
        List<Duplicata> lista = new ArrayList<>();
        if (cobr != null) {
            for (Element dup : Xml.filhos(cobr, "dup")) {
                lista.add(new Duplicata(texto(dup, "nDup"), texto(dup, "dVenc"), texto(dup, "vDup")));
            }
        }
        return lista;
    }

    /** Soma um campo numérico de todos os volumes; nulo se nenhum tiver o campo. */
    private static String soma(List<Element> volumes, String campo) {
        BigDecimal total = null;
        for (Element v : volumes) {
            String t = texto(v, campo);
            if (t != null) {
                total = (total == null ? BigDecimal.ZERO : total).add(new BigDecimal(t));
            }
        }
        return total == null ? null : total.toPlainString();
    }

    private static Element filho(Element pai, String nome) {
        return pai == null ? null : Xml.filho(pai, nome);
    }

    private static String texto(Element pai, String nome) {
        return pai == null ? null : Xml.textoFilho(pai, nome);
    }

    private static Element primeiroFilho(Element pai) {
        if (pai == null) {
            return null;
        }
        NodeList filhos = pai.getChildNodes();
        for (int i = 0; i < filhos.getLength(); i++) {
            Node n = filhos.item(i);
            if (n instanceof Element e) {
                return e;
            }
        }
        return null;
    }

    private static String primeiro(String... valores) {
        for (String v : valores) {
            if (v != null && !v.isEmpty()) {
                return v;
            }
        }
        return null;
    }
}
