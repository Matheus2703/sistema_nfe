package br.com.sistemanfe.dfe.teste;

/** Respostas de exemplo no formato devolvido pela Sefaz RS. */
public final class RespostasSefaz {

    private RespostasSefaz() {
    }

    public static final String STATUS_107 = """
            <?xml version="1.0" encoding="utf-8"?>
            <soap:Envelope xmlns:soap="http://www.w3.org/2003/05/soap-envelope" \
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xmlns:xsd="http://www.w3.org/2001/XMLSchema">
              <soap:Body>
                <nfeResultMsg xmlns="http://www.portalfiscal.inf.br/nfe/wsdl/NFeStatusServico4">
                  <retConsStatServ versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                    <tpAmb>2</tpAmb><verAplic>RS202611</verAplic><cStat>107</cStat>
                    <xMotivo>Servico em Operacao</xMotivo><cUF>43</cUF>
                    <dhRecbto>2026-11-27T10:00:00-03:00</dhRecbto><tMed>1</tMed>
                  </retConsStatServ>
                </nfeResultMsg>
              </soap:Body>
            </soap:Envelope>
            """;

    public static final String NPROT = "143260000012345";

    /** {@code <protNFe>} como a Sefaz RS devolve (com {@code nProt} e {@code digVal} só se autorizada ou denegada). */
    public static final String DIGVAL_FICTICIO = "q2kbAMoVR0SLsXvG0Bo2mm/ilgw=";

    public static String protNFe(String chave, String cStat, String xMotivo) {
        return protNFe(chave, DIGVAL_FICTICIO, cStat, xMotivo);
    }

    public static String protNFe(String chave, String digVal, String cStat, String xMotivo) {
        boolean temProtocolo = cStat.equals("100") || cStat.equals("110") || cStat.equals("302");
        return "<protNFe versao=\"4.00\"><infProt" + (temProtocolo ? " Id=\"ID" + NPROT + "\"" : "") + ">"
                + "<tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><chNFe>" + chave + "</chNFe>"
                + "<dhRecbto>2026-11-27T10:31:00-03:00</dhRecbto>"
                + (temProtocolo ? "<nProt>" + NPROT + "</nProt><digVal>" + digVal + "</digVal>" : "")
                + "<cStat>" + cStat + "</cStat><xMotivo>" + xMotivo + "</xMotivo></infProt></protNFe>";
    }

    /** Lote síncrono processado (104) com o protocolo da nota. */
    public static String autorizacao(String chave, String cStat, String xMotivo) {
        return autorizacao(chave, DIGVAL_FICTICIO, cStat, xMotivo);
    }

    public static String autorizacao(String chave, String digVal, String cStat, String xMotivo) {
        return envelope("NFeAutorizacao4", """
                <retEnviNFe versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                  <tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><cStat>104</cStat>
                  <xMotivo>Lote processado</xMotivo><cUF>43</cUF>
                  <dhRecbto>2026-11-27T10:31:00-03:00</dhRecbto>
                  %s
                </retEnviNFe>""".formatted(protNFe(chave, digVal, cStat, xMotivo)));
    }

    /** Lote recusado inteiro, sem protocolo (ex.: 225 falha no schema). */
    public static String loteRecusado(String cStat, String xMotivo) {
        return envelope("NFeAutorizacao4", """
                <retEnviNFe versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                  <tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><cStat>%s</cStat>
                  <xMotivo>%s</xMotivo><cUF>43</cUF><dhRecbto>2026-11-27T10:31:00-03:00</dhRecbto>
                </retEnviNFe>""".formatted(cStat, xMotivo));
    }

    /** Lote aceito para processamento assíncrono (103), com recibo. */
    public static String loteRecebido(String nRec) {
        return envelope("NFeAutorizacao4", """
                <retEnviNFe versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                  <tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><cStat>103</cStat>
                  <xMotivo>Lote recebido com sucesso</xMotivo><cUF>43</cUF>
                  <dhRecbto>2026-11-27T10:31:00-03:00</dhRecbto>
                  <infRec><nRec>%s</nRec><tMed>1</tMed></infRec>
                </retEnviNFe>""".formatted(nRec));
    }

    /** Consulta protocolo de nota autorizada (100). */
    public static String consultaAutorizada(String chave) {
        return consultaAutorizada(chave, DIGVAL_FICTICIO);
    }

    public static String consultaAutorizada(String chave, String digVal) {
        return envelope("NFeConsultaProtocolo4", """
                <retConsSitNFe versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                  <tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><cStat>100</cStat>
                  <xMotivo>Autorizado o uso da NF-e</xMotivo><cUF>43</cUF>
                  <dhRecbto>2026-11-27T11:00:00-03:00</dhRecbto><chNFe>%s</chNFe>
                  %s
                </retConsSitNFe>""".formatted(chave, protNFe(chave, digVal, "100", "Autorizado o uso da NF-e")));
    }

    /** Consulta protocolo de nota que a Sefaz não conhece (217). */
    public static String consultaNaoConsta(String chave) {
        return envelope("NFeConsultaProtocolo4", """
                <retConsSitNFe versao="4.00" xmlns="http://www.portalfiscal.inf.br/nfe">
                  <tpAmb>2</tpAmb><verAplic>RS20261127</verAplic><cStat>217</cStat>
                  <xMotivo>Rejeicao: NF-e nao consta na base de dados da SEFAZ</xMotivo><cUF>43</cUF>
                  <dhRecbto>2026-11-27T11:00:00-03:00</dhRecbto><chNFe>%s</chNFe>
                </retConsSitNFe>""".formatted(chave));
    }

    private static String envelope(String operacao, String retorno) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<soap:Envelope xmlns:soap=\"http://www.w3.org/2003/05/soap-envelope\">"
                + "<soap:Body><nfeResultMsg xmlns=\"http://www.portalfiscal.inf.br/nfe/wsdl/" + operacao + "\">"
                + retorno + "</nfeResultMsg></soap:Body></soap:Envelope>";
    }
}
