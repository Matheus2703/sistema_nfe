package br.com.sistemanfe.dfe.evento;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.assinatura.AssinadorXml;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import br.com.sistemanfe.dfe.xml.Xml;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Evento de NF-e assinado pelo emitente ({@code <evento>}): cancelamento ou carta de correção.
 *
 * <p>Como na NF-e, o texto é guardado pronto, porque a assinatura vale para esses bytes. O {@code Id} do evento
 * ({@code "ID" + tpEvento + chave + nSeqEvento}) não muda entre envios: reenviar o mesmo evento depois de um
 * timeout é seguro (se ele já tinha sido registrado, a Sefaz responde 573, duplicidade).
 */
public final class EventoNFe {

    static final String VERSAO = "1.00";

    /** Texto fixo exigido na CC-e ({@code xCondUso}), na forma sem acentos aceita pelo schema. */
    public static final String CONDICAO_USO_CCE = "A Carta de Correcao e disciplinada pelo paragrafo 1o-A do art. "
            + "7o do Convenio S/N, de 15 de dezembro de 1970 e pode ser utilizada para regularizacao de erro ocorrido "
            + "na emissao de documento fiscal, desde que o erro nao esteja relacionado com: I - as variaveis que "
            + "determinam o valor do imposto tais como: base de calculo, aliquota, diferenca de preco, quantidade, "
            + "valor da operacao ou da prestacao; II - a correcao de dados cadastrais que implique mudanca do "
            + "remetente ou do destinatario; III - a data de emissao ou de saida.";

    public static final int SEQUENCIA_MAXIMA = 20;

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssxxx",
            Locale.ROOT);
    private static final Pattern PROTOCOLO = Pattern.compile("[0-9]{15}|[0-9]{17}");

    private final TipoEvento tipo;
    private final ChaveAcesso chave;
    private final Ambiente ambiente;
    private final int sequencia;
    private final String xml;

    private EventoNFe(TipoEvento tipo, ChaveAcesso chave, Ambiente ambiente, int sequencia, String xml) {
        this.tipo = tipo;
        this.chave = chave;
        this.ambiente = ambiente;
        this.sequencia = sequencia;
        this.xml = xml;
    }

    /**
     * Cancelamento (110111) de uma nota autorizada.
     *
     * @param protocolo    {@code nProt} da autorização da nota
     * @param justificativa de 15 a 255 caracteres
     * @param dhEvento     data e hora do evento, com o fuso (não pode estar no futuro para a Sefaz)
     */
    public static EventoNFe cancelamento(ChaveAcesso chave, Ambiente ambiente, String protocolo, String justificativa,
                                         OffsetDateTime dhEvento, CertificadoA1 certificado) {
        if (protocolo == null || !PROTOCOLO.matcher(protocolo).matches()) {
            throw new DfeException("Protocolo de autorização inválido: " + protocolo + " (15 ou 17 dígitos).");
        }
        String xJust = texto(justificativa, "A justificativa do cancelamento", 15, 255);
        return assinar(TipoEvento.CANCELAMENTO, chave, ambiente, 1, dhEvento, certificado, det -> {
            Xml.novoFilho(det, "nProt", protocolo);
            Xml.novoFilho(det, "xJust", xJust);
        });
    }

    /**
     * Carta de correção (110110). Cada nova CC-e substitui a anterior: a correção deve repetir tudo o que já foi
     * corrigido antes.
     *
     * @param sequencia {@code nSeqEvento}, de 1 a 20: uma a mais que a última CC-e registrada para a nota
     * @param correcao  de 15 a 1000 caracteres
     */
    public static EventoNFe cartaCorrecao(ChaveAcesso chave, Ambiente ambiente, int sequencia, String correcao,
                                          OffsetDateTime dhEvento, CertificadoA1 certificado) {
        if (sequencia < 1 || sequencia > SEQUENCIA_MAXIMA) {
            throw new DfeException("Sequência da carta de correção fora de 1 a " + SEQUENCIA_MAXIMA + ": "
                    + sequencia + ".");
        }
        String xCorrecao = texto(correcao, "O texto da carta de correção", 15, 1000);
        return assinar(TipoEvento.CARTA_CORRECAO, chave, ambiente, sequencia, dhEvento, certificado, det -> {
            Xml.novoFilho(det, "xCorrecao", xCorrecao);
            Xml.novoFilho(det, "xCondUso", CONDICAO_USO_CCE);
        });
    }

    private static EventoNFe assinar(TipoEvento tipo, ChaveAcesso chave, Ambiente ambiente, int sequencia,
                                     OffsetDateTime dhEvento, CertificadoA1 certificado,
                                     java.util.function.Consumer<Element> detalhe) {
        Objects.requireNonNull(chave, "chave");
        Objects.requireNonNull(ambiente, "ambiente");
        Objects.requireNonNull(dhEvento, "dhEvento");
        AssinadorXml.conferirCnpj(certificado, chave.cnpjEmitente(), "o evento da nota " + chave);

        Document doc = Xml.novoDocumentoNFe("evento", VERSAO);
        Element inf = Xml.novoFilho(doc.getDocumentElement(), "infEvento");
        inf.setAttribute("Id", id(tipo, chave, sequencia));
        Xml.novoFilho(inf, "cOrgao", chave.uf().codigoIbge());
        Xml.novoFilho(inf, "tpAmb", ambiente.codigo());
        Xml.novoFilho(inf, "CNPJ", chave.cnpjEmitente());
        Xml.novoFilho(inf, "chNFe", chave.valor());
        Xml.novoFilho(inf, "dhEvento", DATA_HORA.format(dhEvento));
        Xml.novoFilho(inf, "tpEvento", tipo.codigo());
        Xml.novoFilho(inf, "nSeqEvento", String.valueOf(sequencia));
        Xml.novoFilho(inf, "verEvento", VERSAO);
        Element det = Xml.novoFilho(inf, "detEvento");
        det.setAttribute("versao", VERSAO);
        Xml.novoFilho(det, "descEvento", tipo.descricao());
        detalhe.accept(det);

        AssinadorXml.assinar(inf, certificado);
        String xml = Xml.paraTexto(doc);
        ValidadorXsd.para(tipo.schemaEvento()).validarOuFalhar(xml);
        return new EventoNFe(tipo, chave, ambiente, sequencia, xml);
    }

    /**
     * Relê um evento já assinado (o arquivo gravado antes do envio), para reenviar ou consultar sem gerar outro.
     *
     * @throws DfeException se não for um {@code <evento>} assinado de um tipo suportado
     */
    public static EventoNFe ler(String xml) {
        return ler(xml, true);
    }

    /** @param validar {@code false} para o evento que a Sefaz devolve dentro da consulta (já foi aceito por ela) */
    static EventoNFe ler(String xml, boolean validar) {
        String texto = Xml.semDeclaracao(xml);
        Element raiz = Xml.ler(texto).getDocumentElement();
        if (!"evento".equals(raiz.getLocalName()) || !Xml.NS_NFE.equals(raiz.getNamespaceURI())) {
            throw new DfeException("O XML não é um evento de NF-e (<evento>): a raiz é <" + raiz.getNodeName() + ">.");
        }
        Element inf = Xml.filho(raiz, "infEvento");
        if (inf == null || raiz.getElementsByTagNameNS(Xml.NS_XMLDSIG, "Signature").getLength() != 1) {
            throw new DfeException("Evento sem infEvento ou sem assinatura.");
        }
        TipoEvento tipo = TipoEvento.porCodigo(Xml.textoFilho(inf, "tpEvento"));
        ChaveAcesso chave = ChaveAcesso.de(Xml.textoFilho(inf, "chNFe"));
        int sequencia = Integer.parseInt(Xml.textoFilho(inf, "nSeqEvento"));
        if (!id(tipo, chave, sequencia).equals(inf.getAttribute("Id"))) {
            throw new DfeException("Id do evento não confere com tpEvento, chave e nSeqEvento: "
                    + inf.getAttribute("Id"));
        }
        if (validar) {
            ValidadorXsd.para(tipo.schemaEvento()).validarOuFalhar(texto);
        }
        return new EventoNFe(tipo, chave, Ambiente.porCodigo(Xml.textoFilho(inf, "tpAmb")), sequencia, texto);
    }

    /** {@code "ID" + tpEvento + chave + nSeqEvento (2 dígitos)}. */
    static String id(TipoEvento tipo, ChaveAcesso chave, int sequencia) {
        return "ID" + tipo.codigo() + chave.valor() + String.format(Locale.ROOT, "%02d", sequencia);
    }

    /**
     * Junta espaços e quebras de linha (o schema não aceita quebra de linha nem espaço nas pontas) e confere o
     * tamanho e os caracteres.
     */
    static String texto(String valor, String campo, int minimo, int maximo) {
        String t = valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
        if (t.length() < minimo || t.length() > maximo) {
            throw new DfeException(campo + " deve ter de " + minimo + " a " + maximo + " caracteres; tem "
                    + t.length() + ".");
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c > 'ÿ') {
                throw new DfeException(campo + " tem um caractere que a Sefaz não aceita: '" + c
                        + "' (posição " + (i + 1) + "). Use só letras, números e pontuação comum.");
            }
        }
        return t;
    }

    public TipoEvento tipo() {
        return tipo;
    }

    public ChaveAcesso chave() {
        return chave;
    }

    public Ambiente ambiente() {
        return ambiente;
    }

    /** {@code nSeqEvento}. */
    public int sequencia() {
        return sequencia;
    }

    /** Atributo {@code Id} da {@code infEvento}. */
    public String id() {
        return id(tipo, chave, sequencia);
    }

    /**
     * Texto do {@code detEvento} (na CC-e, a correção; no cancelamento, protocolo e justificativa): serve para
     * saber se um evento já registrado com o mesmo {@code Id} tem o mesmo conteúdo que este.
     */
    public String conteudo() {
        Element inf = Xml.filho(Xml.ler(xml).getDocumentElement(), "infEvento");
        Element det = inf == null ? null : Xml.filho(inf, "detEvento");
        return det == null ? "" : det.getTextContent().strip().replaceAll("\\s+", " ");
    }

    /** {@code <evento xmlns="http://www.portalfiscal.inf.br/nfe" versao="1.00">...<Signature/></evento>}. */
    public String xml() {
        return xml;
    }

    @Override
    public String toString() {
        return "EventoNFe[" + tipo + " " + sequencia + ", " + chave + "]";
    }
}
