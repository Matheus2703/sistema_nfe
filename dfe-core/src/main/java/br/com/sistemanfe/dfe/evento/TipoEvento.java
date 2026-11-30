package br.com.sistemanfe.dfe.evento;

import br.com.sistemanfe.dfe.DfeException;

/**
 * Eventos da NF-e que o emitente registra, com os schemas oficiais de cada um.
 *
 * <p>Cada tipo tem o seu leiaute ({@code detEvento} diferente), então cada um valida no seu próprio schema.
 */
public enum TipoEvento {

    /** Cancelamento: uma vez por nota ({@code nSeqEvento} 1), no prazo da UF (no RS, 24 horas). */
    CANCELAMENTO("110111", "Cancelamento", "eventoCancNFe_v1.00.xsd", "envEventoCancNFe_v1.00.xsd",
            "procEventoCancNFe_v1.00.xsd"),
    /** Carta de correção: até 20 por nota; cada uma substitui a anterior e deve trazer todas as correções. */
    CARTA_CORRECAO("110110", "Carta de Correcao", "CCe_v1.00.xsd", "envCCe_v1.00.xsd", "procCCeNFe_v1.00.xsd");

    private final String codigo;
    private final String descricao;
    private final String schemaEvento;
    private final String schemaEnvio;
    private final String schemaProcessado;

    TipoEvento(String codigo, String descricao, String schemaEvento, String schemaEnvio, String schemaProcessado) {
        this.codigo = codigo;
        this.descricao = descricao;
        this.schemaEvento = schemaEvento;
        this.schemaEnvio = schemaEnvio;
        this.schemaProcessado = schemaProcessado;
    }

    /** {@code tpEvento}. */
    public String codigo() {
        return codigo;
    }

    /** {@code descEvento}, sem acento (o schema aceita as duas formas; sem acento evita problema de encoding). */
    public String descricao() {
        return descricao;
    }

    /** Schema do {@code <evento>} assinado. */
    public String schemaEvento() {
        return schemaEvento;
    }

    /** Schema do lote {@code <envEvento>}. */
    public String schemaEnvio() {
        return schemaEnvio;
    }

    /** Schema do {@code <procEventoNFe>}. */
    public String schemaProcessado() {
        return schemaProcessado;
    }

    public static TipoEvento porCodigo(String codigo) {
        for (TipoEvento t : values()) {
            if (t.codigo.equals(codigo)) {
                return t;
            }
        }
        throw new DfeException("Tipo de evento não suportado: " + codigo + ".");
    }
}
