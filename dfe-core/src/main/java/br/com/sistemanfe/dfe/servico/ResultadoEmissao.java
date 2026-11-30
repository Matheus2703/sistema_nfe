package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;

/**
 * Resultado de {@link EmissaoNFe#emitir}: o que aconteceu com a nota e o que fazer a seguir.
 *
 * @param protocolo protocolo da nota (autorizada, denegada ou rejeitada); nulo quando a Sefaz não processou
 * @param nfeProc   {@code <nfeProc>} pronto para guardar; só para autorizada ou denegada
 * @param cStat     código que decidiu a situação (do protocolo, do lote ou da consulta)
 */
public record ResultadoEmissao(
        Situacao situacao,
        String cStat,
        String xMotivo,
        ProtocoloNFe protocolo,
        String nfeProc) {

    public enum Situacao {
        /** Autorizada (100/150): guardar o {@code nfeProc}. */
        AUTORIZADA,
        /** Uso denegado: número consumido, guardar o {@code nfeProc}; a nota não pode circular. */
        DENEGADA,
        /** A Sefaz recusou a nota: corrigir e enviar de novo (pode ser o mesmo número). */
        REJEITADA,
        /** A Sefaz recusou o lote inteiro (schema, certificado, consumo indevido...), sem olhar a nota. */
        LOTE_RECUSADO,
        /**
         * A Sefaz confirmou que não conhece a nota (217) depois de uma falha no envio: reenviar o MESMO XML
         * assinado.
         */
        NAO_RECEBIDA,
        /**
         * Não foi possível saber o resultado (sem resposta, ainda em processamento). Consultar pela chave mais
         * tarde; nunca reenviar com outro número.
         */
        PENDENTE
    }

    public boolean autorizada() {
        return situacao == Situacao.AUTORIZADA;
    }
}
