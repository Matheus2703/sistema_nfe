package br.com.sistemanfe.cli;

import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.DadosNFe;
import br.com.sistemanfe.dfe.nfe.Destinatario;
import br.com.sistemanfe.dfe.nfe.Emitente;
import br.com.sistemanfe.dfe.nfe.Endereco;
import br.com.sistemanfe.dfe.nfe.IndicadorIEDestinatario;
import br.com.sistemanfe.dfe.nfe.IndicadorPresenca;
import br.com.sistemanfe.dfe.nfe.ItemNFe;
import br.com.sistemanfe.dfe.nfe.MeioPagamento;
import br.com.sistemanfe.dfe.nfe.OrigemMercadoria;
import br.com.sistemanfe.dfe.nfe.Pagamento;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Lê os dados de uma nota de teste de um arquivo {@code .properties} (UTF-8). Modelo comentado em
 * {@code docs/nota-teste.exemplo.properties}.
 *
 * <p>Erros de preenchimento viram {@link IllegalArgumentException} com o nome da chave, para o usuário corrigir
 * o arquivo.
 */
final class ArquivoNota {

    private final Properties p;
    private final String origem;

    private ArquivoNota(Properties p, String origem) {
        this.p = p;
        this.origem = origem;
    }

    static ArquivoNota ler(Path arquivo) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + arquivo, e);
        }
        return new ArquivoNota(p, arquivo.getFileName().toString());
    }

    static ArquivoNota de(Properties p) {
        return new ArquivoNota(p, "arquivo da nota");
    }

    /** Série da nota (padrão 1). */
    int serie() {
        return inteiro("serie", 1);
    }

    /**
     * @param cnpjCertificado usado quando o arquivo não informa {@code emitente.cnpj}
     */
    DadosNFe dados(Ambiente ambiente, int numero, int serie, OffsetDateTime emissao, String cnpjCertificado) {
        Emitente emitente = new Emitente(
                opcional("emitente.cnpj") != null ? digitos("emitente.cnpj") : exigirValor(cnpjCertificado,
                        "emitente.cnpj (o certificado não tem CNPJ)"),
                obrigatorio("emitente.razaoSocial"),
                opcional("emitente.nomeFantasia"),
                digitos("emitente.ie"),
                endereco("emitente"));
        Destinatario destinatario = new Destinatario(
                digitos("destinatario.documento"),
                obrigatorio("destinatario.nome"),
                endereco("destinatario"),
                indicadorIE(),
                opcional("destinatario.ie") == null ? null : digitos("destinatario.ie"),
                opcional("destinatario.email"));

        List<ItemNFe> itens = itens();
        BigDecimal total = itens.stream().map(ItemNFe::valorTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Pagamento> pagamentos = List.of(new Pagamento(meioPagamento(), total));

        return new DadosNFe(ambiente, valor("natureza", "VENDA DE MERCADORIA"), serie, numero, emissao, emitente,
                destinatario, itens, pagamentos, simNao("consumidorFinal", false), presenca());
    }

    private Endereco endereco(String prefixo) {
        String uf = obrigatorio(prefixo + ".uf").toUpperCase(Locale.ROOT);
        UF ufEnum;
        try {
            ufEnum = UF.valueOf(uf);
        } catch (IllegalArgumentException e) {
            throw erro(prefixo + ".uf", "UF inválida: " + uf);
        }
        return new Endereco(
                obrigatorio(prefixo + ".logradouro"),
                obrigatorio(prefixo + ".numero"),
                opcional(prefixo + ".complemento"),
                obrigatorio(prefixo + ".bairro"),
                digitos(prefixo + ".codigoMunicipio"),
                obrigatorio(prefixo + ".municipio"),
                ufEnum,
                digitos(prefixo + ".cep"),
                opcional(prefixo + ".telefone") == null ? null : digitos(prefixo + ".telefone"));
    }

    private List<ItemNFe> itens() {
        List<ItemNFe> itens = new ArrayList<>();
        for (int i = 1; opcional("item." + i + ".codigo") != null; i++) {
            String k = "item." + i + ".";
            itens.add(new ItemNFe(
                    obrigatorio(k + "codigo"),
                    obrigatorio(k + "descricao"),
                    opcional(k + "gtin"),
                    digitos(k + "ncm"),
                    digitos(k + "cfop"),
                    obrigatorio(k + "unidade"),
                    decimal(k + "quantidade"),
                    decimal(k + "valorUnitario"),
                    origem(k + "origem")));
        }
        if (itens.isEmpty()) {
            throw erro("item.1.codigo", "a nota precisa de pelo menos um item (item.1.codigo, item.1.descricao...)");
        }
        return itens;
    }

    private IndicadorIEDestinatario indicadorIE() {
        String v = valor("destinatario.indicadorIE", "nao_contribuinte").toLowerCase(Locale.ROOT);
        return switch (v) {
            case "contribuinte", "1" -> IndicadorIEDestinatario.CONTRIBUINTE;
            case "isento", "2" -> IndicadorIEDestinatario.CONTRIBUINTE_ISENTO;
            case "nao_contribuinte", "9" -> IndicadorIEDestinatario.NAO_CONTRIBUINTE;
            default -> throw erro("destinatario.indicadorIE", "use contribuinte, isento ou nao_contribuinte");
        };
    }

    private MeioPagamento meioPagamento() {
        String v = valor("pagamento.meio", "dinheiro").toLowerCase(Locale.ROOT);
        return switch (v) {
            case "dinheiro", "01" -> MeioPagamento.DINHEIRO;
            case "cheque", "02" -> MeioPagamento.CHEQUE;
            case "boleto", "15" -> MeioPagamento.BOLETO_BANCARIO;
            case "deposito", "16" -> MeioPagamento.DEPOSITO_BANCARIO;
            case "transferencia", "18" -> MeioPagamento.TRANSFERENCIA_BANCARIA;
            default -> throw erro("pagamento.meio", "use dinheiro, cheque, boleto, deposito ou transferencia");
        };
    }

    private IndicadorPresenca presenca() {
        String v = valor("presenca", "presencial").toLowerCase(Locale.ROOT);
        return switch (v) {
            case "presencial", "1" -> IndicadorPresenca.PRESENCIAL;
            case "internet", "2" -> IndicadorPresenca.INTERNET;
            case "teleatendimento", "3" -> IndicadorPresenca.TELEATENDIMENTO;
            case "fora_do_estabelecimento", "5" -> IndicadorPresenca.PRESENCIAL_FORA_DO_ESTABELECIMENTO;
            case "outros", "9" -> IndicadorPresenca.OUTROS;
            case "nao_se_aplica", "0" -> IndicadorPresenca.NAO_SE_APLICA;
            default -> throw erro("presenca", "use presencial, internet, teleatendimento, fora_do_estabelecimento, "
                    + "outros ou nao_se_aplica");
        };
    }

    private OrigemMercadoria origem(String chave) {
        String v = valor(chave, "0");
        for (OrigemMercadoria o : OrigemMercadoria.values()) {
            if (o.codigo().equals(v)) {
                return o;
            }
        }
        throw erro(chave, "origem da mercadoria deve ser de 0 a 8");
    }

    private boolean simNao(String chave, boolean padrao) {
        String v = opcional(chave);
        if (v == null) {
            return padrao;
        }
        return switch (v.toLowerCase(Locale.ROOT)) {
            case "sim", "s", "true", "1" -> true;
            case "nao", "não", "n", "false", "0" -> false;
            default -> throw erro(chave, "use sim ou nao");
        };
    }

    private int inteiro(String chave, int padrao) {
        String v = opcional(chave);
        if (v == null) {
            return padrao;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw erro(chave, "número inteiro inválido: " + v);
        }
    }

    private BigDecimal decimal(String chave) {
        String v = obrigatorio(chave).replace(',', '.');
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException e) {
            throw erro(chave, "número inválido: " + v + " (use ponto ou vírgula para as casas decimais)");
        }
    }

    /** Valor só com dígitos, aceitando pontuação no arquivo (CNPJ, CEP, telefone...). */
    private String digitos(String chave) {
        String v = obrigatorio(chave);
        String so = v.replaceAll("[.\\-/() ]", "");
        if (!so.matches("[0-9A-Z]+")) {
            throw erro(chave, "valor inválido: " + v);
        }
        return so;
    }

    private String valor(String chave, String padrao) {
        String v = opcional(chave);
        return v == null ? padrao : v;
    }

    private String obrigatorio(String chave) {
        String v = opcional(chave);
        if (v == null) {
            throw erro(chave, "não preenchido");
        }
        return v;
    }

    private String opcional(String chave) {
        String v = p.getProperty(chave);
        return v == null || v.isBlank() ? null : v.strip();
    }

    private String exigirValor(String valor, String chave) {
        if (valor == null || valor.isBlank()) {
            throw erro(chave, "não preenchido");
        }
        return valor;
    }

    private IllegalArgumentException erro(String chave, String problema) {
        return new IllegalArgumentException(origem + ": " + chave + ": " + problema);
    }
}
