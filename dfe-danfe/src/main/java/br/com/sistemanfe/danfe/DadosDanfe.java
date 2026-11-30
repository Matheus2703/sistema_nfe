package br.com.sistemanfe.danfe;

import java.util.List;

/**
 * Tudo o que o DANFE mostra, já lido do {@code nfeProc}. Valores ficam como texto do XML (ponto decimal); a
 * formatação brasileira é feita na hora de desenhar.
 *
 * @param tpNF      0 = entrada, 1 = saída
 * @param tpAmb     1 = produção, 2 = homologação (homologação sai com "SEM VALOR FISCAL")
 * @param protocolo número do protocolo de autorização; nulo se a nota não tem protocolo
 */
public record DadosDanfe(
        String chave,
        String numero,
        String serie,
        String tpNF,
        String tpAmb,
        String naturezaOperacao,
        String dataHoraEmissao,
        String dataHoraSaidaEntrada,
        Participante emitente,
        Participante destinatario,
        String protocolo,
        String dataHoraProtocolo,
        Totais totais,
        Transporte transporte,
        List<Duplicata> duplicatas,
        List<Item> itens,
        String informacoesComplementares,
        String informacoesFisco,
        boolean simplesNacional) {

    public DadosDanfe {
        duplicatas = List.copyOf(duplicatas);
        itens = List.copyOf(itens);
    }

    public boolean homologacao() {
        return "2".equals(tpAmb);
    }

    /** Emitente, destinatário ou transportador. */
    public record Participante(
            String nome,
            String nomeFantasia,
            String documento,
            String inscricaoEstadual,
            String inscricaoEstadualST,
            String logradouro,
            String numero,
            String complemento,
            String bairro,
            String municipio,
            String uf,
            String cep,
            String telefone) {
    }

    /** Grupo {@code ICMSTot}. */
    public record Totais(
            String vBC,
            String vICMS,
            String vBCST,
            String vST,
            String vII,
            String vICMSUFRemet,
            String vFCPUFDest,
            String vPIS,
            String vProd,
            String vFrete,
            String vSeg,
            String vDesc,
            String vOutro,
            String vIPI,
            String vICMSUFDest,
            String vTotTrib,
            String vCOFINS,
            String vNF) {
    }

    /**
     * Grupo {@code transp}.
     *
     * @param modalidadeFrete {@code modFrete}: 0 emitente, 1 destinatário, 2 terceiros, 3/4 próprio, 9 sem frete
     */
    public record Transporte(
            String modalidadeFrete,
            Participante transportador,
            String placa,
            String ufPlaca,
            String rntc,
            String quantidade,
            String especie,
            String marca,
            String numeracao,
            String pesoBruto,
            String pesoLiquido) {
    }

    public record Duplicata(String numero, String vencimento, String valor) {
    }

    /**
     * Um item ({@code det}).
     *
     * @param cst origem + CST (ou CSOSN no Simples Nacional), como o DANFE mostra (ex.: {@code 0102})
     */
    public record Item(
            String codigo,
            String descricao,
            String ncm,
            String cst,
            String cfop,
            String unidade,
            String quantidade,
            String valorUnitario,
            String valorTotal,
            String baseIcms,
            String valorIcms,
            String valorIpi,
            String aliquotaIcms,
            String aliquotaIpi,
            String informacoesAdicionais) {
    }
}
