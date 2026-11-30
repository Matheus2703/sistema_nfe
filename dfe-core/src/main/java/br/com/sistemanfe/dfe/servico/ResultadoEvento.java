package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.evento.EventoProcessado;

/**
 * Resultado de {@link RegistroEvento}.
 *
 * @param processado o {@code procEventoNFe} para guardar; só em {@link Situacao#REGISTRADO} (pode faltar se a
 *                   Sefaz confirmou o cancelamento pela situação da nota mas não devolveu o evento) e em
 *                   {@link Situacao#OUTRO_REGISTRADO} (é o evento que está registrado, não este)
 */
public record ResultadoEvento(Situacao situacao, String cStat, String xMotivo, EventoProcessado processado) {

    public enum Situacao {
        /** Evento registrado (135, 136, 155), agora ou num envio anterior. */
        REGISTRADO,
        /** A Sefaz recusou o evento (ex.: 501 fora do prazo, 580 nota já cancelada): nada foi registrado. */
        REJEITADO,
        /** O lote inteiro foi recusado (ex.: 215 falha no schema): nada foi registrado. */
        LOTE_RECUSADO,
        /**
         * Já existe um evento com o mesmo tipo e sequência, mas com outro conteúdo (ex.: uma CC-e anterior com o
         * mesmo número). Na CC-e, use a sequência seguinte.
         */
        OUTRO_REGISTRADO,
        /** Depois de um envio sem resposta, a consulta não mostra o evento: reenviar o mesmo evento é seguro. */
        NAO_ENCONTRADO,
        /** Sem resposta conclusiva: consultar mais tarde, sem gerar evento novo. */
        PENDENTE
    }

    public boolean registrado() {
        return situacao == Situacao.REGISTRADO;
    }
}
