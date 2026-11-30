package br.com.sistemanfe.dfe.servico;

/**
 * Retorno da inutilização ({@code retInutNFe}).
 *
 * <p>102 = inutilização homologada. Rejeições comuns: 241 (um número da faixa já foi usado), 256 (um número da
 * faixa já está inutilizado), 563 (já existe pedido para a mesma faixa).
 *
 * @param procInutNFe o {@code <procInutNFe>} para guardar; só quando homologada
 * @param xmlRetorno  XML original devolvido pela Sefaz
 */
public record RetornoInutilizacao(
        String cStat,
        String xMotivo,
        String tpAmb,
        String verAplic,
        String dhRecbto,
        String nProt,
        String procInutNFe,
        String xmlRetorno) {

    public static final String HOMOLOGADA = "102";

    public boolean homologada() {
        return HOMOLOGADA.equals(cStat);
    }
}
