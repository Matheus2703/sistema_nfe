package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;

/**
 * Retorno da consulta protocolo ({@code retConsSitNFe}).
 *
 * <p>Códigos mais comuns: 100 autorizada, 101 cancelada, 110 denegada, 217 a nota não consta na base da Sefaz
 * (pode ser enviada), 562/613 chave com erro.
 *
 * @param protocolo protocolo de autorização ou denegação; nulo se a nota não existe na Sefaz
 * @param xmlRetorno XML original devolvido pela Sefaz (para auditoria)
 */
public record RetornoConsultaProtocolo(
        String cStat,
        String xMotivo,
        String tpAmb,
        String cUF,
        String verAplic,
        String dhRecbto,
        String chNFe,
        ProtocoloNFe protocolo,
        String xmlRetorno) {

    public static final String NAO_CONSTA = "217";
    public static final String CANCELADA = "101";

    /** A Sefaz não conhece a nota: o envio não chegou ou não foi processado. */
    public boolean naoConsta() {
        return NAO_CONSTA.equals(cStat);
    }

    public boolean cancelada() {
        return CANCELADA.equals(cStat);
    }

    /** Autorizada e ainda válida (não cancelada). */
    public boolean autorizada() {
        return protocolo != null && protocolo.autorizada() && !cancelada();
    }
}
