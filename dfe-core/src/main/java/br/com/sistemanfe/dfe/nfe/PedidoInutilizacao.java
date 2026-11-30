package br.com.sistemanfe.dfe.nfe;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.assinatura.AssinadorXml;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Pedido de inutilização de uma faixa de numeração ({@code <inutNFe>}) assinado pelo emitente.
 *
 * <p>Serve para números que foram pulados e nunca serão usados (ex.: falha no sistema): a Sefaz exige que a
 * sequência não tenha buracos sem explicação. Só vale para números que não foram autorizados nem denegados.
 */
public final class PedidoInutilizacao {

    static final String VERSAO = "4.00";
    static final String SCHEMA = "inutNFe_v4.00.xsd";
    static final String SCHEMA_PROCESSADO = "procInutNFe_v4.00.xsd";
    private static final Pattern CNPJ = Pattern.compile("[0-9]{14}");

    private final Ambiente ambiente;
    private final UF uf;
    private final ModeloDocumento modelo;
    private final int serie;
    private final int inicio;
    private final int fim;
    private final String id;
    private final String xml;

    private PedidoInutilizacao(Ambiente ambiente, UF uf, ModeloDocumento modelo, int serie, int inicio, int fim,
                               String id, String xml) {
        this.ambiente = ambiente;
        this.uf = uf;
        this.modelo = modelo;
        this.serie = serie;
        this.inicio = inicio;
        this.fim = fim;
        this.id = id;
        this.xml = xml;
    }

    /**
     * @param ano          ano da inutilização com 2 dígitos (normalmente o ano corrente)
     * @param inicio       primeiro número da faixa
     * @param fim          último número da faixa (igual a {@code inicio} para um número só)
     * @param justificativa de 15 a 255 caracteres
     */
    public static PedidoInutilizacao assinar(Ambiente ambiente, UF uf, String cnpj, ModeloDocumento modelo, int ano,
                                             int serie, int inicio, int fim, String justificativa,
                                             CertificadoA1 certificado) {
        Objects.requireNonNull(ambiente, "ambiente");
        Objects.requireNonNull(uf, "uf");
        Objects.requireNonNull(modelo, "modelo");
        if (cnpj == null || !CNPJ.matcher(cnpj).matches()) {
            throw new DfeException("CNPJ inválido para a inutilização: " + cnpj + " (14 dígitos).");
        }
        if (ano < 0 || ano > 99) {
            throw new DfeException("Ano da inutilização deve ter 2 dígitos: " + ano + ".");
        }
        if (serie < 0 || serie > 999) {
            throw new DfeException("Série fora do intervalo de 0 a 999: " + serie + ".");
        }
        if (inicio < 1 || fim > 999_999_999 || fim < inicio) {
            throw new DfeException("Faixa de numeração inválida: " + inicio + " a " + fim + ".");
        }
        String xJust = justificativa == null ? "" : justificativa.strip().replaceAll("\\s+", " ");
        if (xJust.length() < 15 || xJust.length() > 255) {
            throw new DfeException("A justificativa da inutilização deve ter de 15 a 255 caracteres; tem "
                    + xJust.length() + ".");
        }
        AssinadorXml.conferirCnpj(certificado, cnpj, "a inutilização");

        String id = "ID" + uf.codigoIbge() + String.format(Locale.ROOT, "%02d", ano) + cnpj + modelo.codigo()
                + String.format(Locale.ROOT, "%03d%09d%09d", serie, inicio, fim);
        Document doc = Xml.novoDocumentoNFe("inutNFe", VERSAO);
        Element inf = Xml.novoFilho(doc.getDocumentElement(), "infInut");
        inf.setAttribute("Id", id);
        Xml.novoFilho(inf, "tpAmb", ambiente.codigo());
        Xml.novoFilho(inf, "xServ", "INUTILIZAR");
        Xml.novoFilho(inf, "cUF", uf.codigoIbge());
        Xml.novoFilho(inf, "ano", String.format(Locale.ROOT, "%02d", ano));
        Xml.novoFilho(inf, "CNPJ", cnpj);
        Xml.novoFilho(inf, "mod", modelo.codigo());
        Xml.novoFilho(inf, "serie", String.valueOf(serie));
        Xml.novoFilho(inf, "nNFIni", String.valueOf(inicio));
        Xml.novoFilho(inf, "nNFFin", String.valueOf(fim));
        Xml.novoFilho(inf, "xJust", xJust);

        AssinadorXml.assinar(inf, certificado);
        String xml = Xml.paraTexto(doc);
        ValidadorXsd.para(SCHEMA).validarOuFalhar(xml);
        return new PedidoInutilizacao(ambiente, uf, modelo, serie, inicio, fim, id, xml);
    }

    /**
     * Junta o pedido e o retorno da Sefaz no {@code <ProcInutNFe>} (o arquivo que se guarda; o schema oficial usa a raiz com P maiúsculo).
     *
     * @param retInutNFe {@code <retInutNFe>} exatamente como veio da Sefaz
     * @throws DfeException se o resultado não passar em {@code procInutNFe_v4.00.xsd}
     */
    public String processado(String retInutNFe) {
        String proc = "<ProcInutNFe xmlns=\"" + Xml.NS_NFE + "\" versao=\"" + VERSAO + "\">" + xml + retInutNFe
                + "</ProcInutNFe>";
        ValidadorXsd.para(SCHEMA_PROCESSADO).validarOuFalhar(proc);
        return proc;
    }

    public Ambiente ambiente() {
        return ambiente;
    }

    public UF uf() {
        return uf;
    }

    public ModeloDocumento modelo() {
        return modelo;
    }

    public int serie() {
        return serie;
    }

    public int inicio() {
        return inicio;
    }

    public int fim() {
        return fim;
    }

    /** Atributo {@code Id} da {@code infInut}. */
    public String id() {
        return id;
    }

    /** {@code <inutNFe xmlns="http://www.portalfiscal.inf.br/nfe" versao="4.00">...<Signature/></inutNFe>}. */
    public String xml() {
        return xml;
    }

    @Override
    public String toString() {
        return "PedidoInutilizacao[" + id + "]";
    }
}
