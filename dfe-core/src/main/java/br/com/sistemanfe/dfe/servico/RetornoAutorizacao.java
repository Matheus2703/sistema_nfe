package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;

/**
 * Retorno do envio do lote ({@code retEnviNFe}).
 *
 * <p>O {@code cStat} daqui é o do <em>lote</em>: 104 quer dizer que o lote foi processado e o resultado da nota
 * está no {@link #protocolo()}. Outros códigos (225 schema, 215 falha no XML, 656 consumo indevido...) recusam o
 * lote inteiro, sem protocolo.
 *
 * @param nRec      número do recibo; só vem quando a Sefaz processa de forma assíncrona (cStat 103)
 * @param protocolo resultado da nota; nulo se o lote não foi processado
 * @param xmlRetorno XML original devolvido pela Sefaz (para auditoria)
 */
public record RetornoAutorizacao(
        String cStat,
        String xMotivo,
        String tpAmb,
        String cUF,
        String verAplic,
        String dhRecbto,
        String nRec,
        ProtocoloNFe protocolo,
        String xmlRetorno) {

    public static final String LOTE_RECEBIDO = "103";
    public static final String LOTE_PROCESSADO = "104";

    public boolean loteProcessado() {
        return LOTE_PROCESSADO.equals(cStat) && protocolo != null;
    }

    /**
     * A Sefaz aceitou o lote mas não o processou na hora. O resultado sai depois: consultar a nota pela chave
     * ({@link ConsultaProtocolo}).
     */
    public boolean aguardandoProcessamento() {
        return LOTE_RECEBIDO.equals(cStat);
    }

    public boolean autorizada() {
        return loteProcessado() && protocolo.autorizada();
    }
}
