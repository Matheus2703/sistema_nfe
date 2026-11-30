package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.evento.RetornoEvento;

/**
 * Retorno da recepção de eventos ({@code retEnvEvento}).
 *
 * <p>128 = lote processado: o resultado do evento está no {@code retEvento}. Outros códigos recusam o lote inteiro
 * (ex.: 215 falha no schema, 491/492 evento inválido), sem {@code retEvento}.
 *
 * @param retEvento resultado do evento; nulo se o lote foi recusado
 * @param xmlRetorno XML original devolvido pela Sefaz (para auditoria)
 */
public record RetornoRecepcaoEvento(
        String idLote,
        String tpAmb,
        String verAplic,
        String cOrgao,
        String cStat,
        String xMotivo,
        RetornoEvento retEvento,
        String xmlRetorno) {

    public static final String LOTE_PROCESSADO = "128";

    public boolean loteProcessado() {
        return LOTE_PROCESSADO.equals(cStat) && retEvento != null;
    }
}
