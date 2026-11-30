package br.com.sistemanfe.danfe;

import br.com.sistemanfe.danfe.DadosDanfe.Duplicata;
import br.com.sistemanfe.danfe.DadosDanfe.Item;
import br.com.sistemanfe.danfe.DadosDanfe.Participante;
import br.com.sistemanfe.danfe.DadosDanfe.Totais;
import br.com.sistemanfe.danfe.DadosDanfe.Transporte;
import br.com.sistemanfe.danfe.Desenho.Alinhamento;
import br.com.sistemanfe.dfe.DfeException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static br.com.sistemanfe.danfe.Desenho.NEGRITO;
import static br.com.sistemanfe.danfe.Desenho.NORMAL;
import static br.com.sistemanfe.danfe.Formato.dinheiro;
import static br.com.sistemanfe.danfe.Formato.texto;

/**
 * DANFE da NF-e em retrato, folha A4, no leiaute do MOC (Anexo II): canhoto, identificação do emitente com o quadro
 * DANFE, código de barras e chave de acesso, destinatário, fatura, cálculo do imposto, transportador, produtos e
 * dados adicionais.
 *
 * <p>Os produtos que não cabem na primeira folha continuam nas seguintes, que repetem o cabeçalho (emitente,
 * número, chave) com "FOLHA n/total". Em homologação o DANFE sai com "SEM VALOR FISCAL"; uma nota cancelada pode
 * sair com "CANCELADA".
 */
public final class GeradorDanfe {

    static final float MARGEM = 7f;
    static final float LARGURA = 196f;
    static final float ALTURA_PAGINA = 297f;
    static final float LIMITE = ALTURA_PAGINA - MARGEM;
    static final float CAMPO = 7f;
    static final float TITULO = 3.5f;
    static final float ALTURA_CABECALHO = 33f;
    static final float ALTURA_ADICIONAIS = 28f;
    static final float FONTE_ITEM = 6f;
    static final float LINHA_ITEM = 2.5f;
    static final float CABECALHO_ITENS = 6f;

    private static final String[] ROTULOS_ITENS = {"CÓDIGO PRODUTO", "DESCRIÇÃO DO PRODUTO / SERVIÇO", "NCM/SH",
            "O/CST", "CFOP", "UN", "QUANT.", "VALOR UNIT.", "VALOR TOTAL", "B.CÁLC. ICMS", "VALOR ICMS",
            "VALOR IPI", "ALÍQ. ICMS", "ALÍQ. IPI"};
    private static final float[] LARGURAS_ITENS = {15, 52, 12, 10, 8, 8, 13, 15, 15, 13, 11, 10, 7, 7};
    private static final Alinhamento[] ALINHAMENTOS_ITENS = {Alinhamento.ESQUERDA, Alinhamento.ESQUERDA,
            Alinhamento.CENTRO, Alinhamento.CENTRO, Alinhamento.CENTRO, Alinhamento.CENTRO, Alinhamento.DIREITA,
            Alinhamento.DIREITA, Alinhamento.DIREITA, Alinhamento.DIREITA, Alinhamento.DIREITA, Alinhamento.DIREITA,
            Alinhamento.DIREITA, Alinhamento.DIREITA};

    private GeradorDanfe() {
    }

    /** DANFE do {@code nfeProc} informado. */
    public static byte[] gerar(String nfeProc) {
        return gerar(LeitorNFeProc.ler(nfeProc), false);
    }

    /**
     * @param cancelada {@code true} para marcar o DANFE como "CANCELADA" (nota com evento de cancelamento)
     * @return o PDF
     */
    public static byte[] gerar(DadosDanfe d, boolean cancelada) {
        List<Linha> linhas = new ArrayList<>();
        for (Item item : d.itens()) {
            linhas.add(Linha.de(item));
        }
        float inicioItensPrimeira = inicioItens(d);
        float fimItensPrimeira = LIMITE - ALTURA_ADICIONAIS - TITULO - 1f;
        float inicioItensDemais = MARGEM + ALTURA_CABECALHO + 1f;
        List<List<Linha>> paginas = paginar(linhas, fimItensPrimeira - inicioItensPrimeira - TITULO - CABECALHO_ITENS,
                LIMITE - inicioItensDemais - TITULO - CABECALHO_ITENS);

        try (PDDocument doc = new PDDocument()) {
            PDDocumentInformation info = doc.getDocumentInformation();
            info.setTitle("DANFE " + d.chave());
            info.setCreator("sistema_nfe");
            for (int p = 0; p < paginas.size(); p++) {
                PDPage pagina = new PDPage(PDRectangle.A4);
                doc.addPage(pagina);
                try (Desenho g = new Desenho(doc, pagina)) {
                    String folha = (p + 1) + "/" + paginas.size();
                    float yItens;
                    float fimItens;
                    if (p == 0) {
                        canhoto(g, d);
                        cabecalho(g, d, MARGEM + 20f, folha);
                        corpo(g, d);
                        yItens = inicioItensPrimeira;
                        fimItens = fimItensPrimeira;
                        adicionais(g, d, fimItensPrimeira + 1f);
                    } else {
                        cabecalho(g, d, MARGEM, folha);
                        yItens = inicioItensDemais;
                        fimItens = LIMITE;
                    }
                    itens(g, d, paginas.get(p), yItens, fimItens);
                    marcas(g, d, cancelada, yItens, fimItens);
                }
            }
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            doc.save(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new DfeException("Erro ao gerar o DANFE: " + e.getMessage(), e);
        }
    }

    /** Divide as linhas de itens pelas folhas; a primeira folha tem menos espaço. */
    static List<List<Linha>> paginar(List<Linha> linhas, float espacoPrimeira, float espacoDemais) {
        List<List<Linha>> paginas = new ArrayList<>();
        List<Linha> atual = new ArrayList<>();
        float livre = espacoPrimeira;
        for (Linha l : linhas) {
            if (l.altura() > livre && !atual.isEmpty()) {
                paginas.add(atual);
                atual = new ArrayList<>();
                livre = espacoDemais;
            }
            atual.add(l);
            livre -= l.altura();
        }
        paginas.add(atual);
        return paginas;
    }

    // ---------------------------------------------------------------- canhoto e cabeçalho

    private static void canhoto(Desenho g, DadosDanfe d) {
        float x = MARGEM;
        float y = MARGEM;
        Participante dest = d.destinatario();
        String recebemos = "RECEBEMOS DE " + texto(d.emitente().nome()) + " OS PRODUTOS E/OU SERVIÇOS CONSTANTES DA "
                + "NOTA FISCAL ELETRÔNICA INDICADA AO LADO. EMISSÃO: " + Formato.data(d.dataHoraEmissao())
                + " VALOR TOTAL: R$ " + dinheiro(d.totais().vNF())
                + (dest == null ? "" : " DESTINATÁRIO: " + texto(dest.nome()) + " - " + endereco(dest));
        g.retangulo(x, y, 156f, 8.5f);
        g.paragrafo(x + 0.8f, y + 0.6f, 154.4f, recebemos, NORMAL, 5.5f, 2.3f, 3, Alinhamento.ESQUERDA);
        g.campo(x, y + 8.5f, 36f, 8.5f, "DATA DE RECEBIMENTO", "");
        g.campo(x + 36f, y + 8.5f, 120f, 8.5f, "IDENTIFICAÇÃO E ASSINATURA DO RECEBEDOR", "");
        g.retangulo(x + 156f, y, 40f, 17f);
        g.texto(x + 156f, y + 5f, 40f, "NF-e", NEGRITO, 11f, Alinhamento.CENTRO);
        g.texto(x + 156f, y + 10.5f, 40f, "Nº " + Formato.numeroNota(d.numero()), NEGRITO, 9f, Alinhamento.CENTRO);
        g.texto(x + 156f, y + 15f, 40f, "SÉRIE " + Formato.serie(d.serie()), NEGRITO, 9f, Alinhamento.CENTRO);
        g.linhaTracejada(x, y + 18.5f, x + LARGURA);
    }

    /** Logradouro, número, complemento, bairro, município e UF numa linha (para o canhoto). */
    static String endereco(Participante p) {
        StringBuilder sb = new StringBuilder(texto(p.logradouro()));
        if (!Formato.vazio(p.numero())) {
            sb.append(", ").append(p.numero());
        }
        if (!Formato.vazio(p.complemento())) {
            sb.append(" - ").append(p.complemento());
        }
        if (!Formato.vazio(p.bairro())) {
            sb.append(" - ").append(p.bairro());
        }
        if (!Formato.vazio(p.municipio())) {
            sb.append(" - ").append(p.municipio()).append("/").append(texto(p.uf()));
        }
        return sb.toString();
    }

    private static void cabecalho(Desenho g, DadosDanfe d, float y, String folha) {
        float x = MARGEM;
        Participante e = d.emitente();

        g.retangulo(x, y, 80f, ALTURA_CABECALHO);
        g.texto(x + 0.8f, y + 2.1f, "IDENTIFICAÇÃO DO EMITENTE", NORMAL, Desenho.TAMANHO_ROTULO);
        g.paragrafo(x + 2f, y + 4f, 76f, texto(e.nome()), NEGRITO, 9f, 3.6f, 2, Alinhamento.CENTRO);
        List<String> endereco = new ArrayList<>();
        endereco.add(texto(e.logradouro()) + ", " + texto(e.numero())
                + (Formato.vazio(e.complemento()) ? "" : " - " + e.complemento()));
        endereco.add(texto(e.bairro()) + " - CEP: " + Formato.cep(e.cep()));
        endereco.add(texto(e.municipio()) + " - " + texto(e.uf())
                + (Formato.vazio(e.telefone()) ? "" : " - Fone: " + Formato.telefone(e.telefone())));
        for (int i = 0; i < endereco.size(); i++) {
            g.texto(x + 2f, y + 17f + i * 3.4f, 76f, endereco.get(i), NORMAL, 7f, Alinhamento.CENTRO);
        }

        float xd = x + 80f;
        g.retangulo(xd, y, 32f, ALTURA_CABECALHO);
        g.texto(xd, y + 5.5f, 32f, "DANFE", NEGRITO, 12f, Alinhamento.CENTRO);
        g.texto(xd, y + 8.6f, 32f, "DOCUMENTO AUXILIAR DA", NORMAL, 5.5f, Alinhamento.CENTRO);
        g.texto(xd, y + 10.8f, 32f, "NOTA FISCAL ELETRÔNICA", NORMAL, 5.5f, Alinhamento.CENTRO);
        g.texto(xd + 3f, y + 14.6f, "0 - ENTRADA", NORMAL, 6.5f);
        g.texto(xd + 3f, y + 17.6f, "1 - SAÍDA", NORMAL, 6.5f);
        g.retangulo(xd + 22f, y + 12.3f, 6f, 6f);
        g.texto(xd + 22f, y + 16.8f, 6f, texto(d.tpNF()), NEGRITO, 11f, Alinhamento.CENTRO);
        g.texto(xd, y + 23f, 32f, "Nº " + Formato.numeroNota(d.numero()), NEGRITO, 8.5f, Alinhamento.CENTRO);
        g.texto(xd, y + 26.6f, 32f, "SÉRIE " + Formato.serie(d.serie()), NEGRITO, 8.5f, Alinhamento.CENTRO);
        g.texto(xd, y + 30.6f, 32f, "FOLHA " + folha, NORMAL, 7.5f, Alinhamento.CENTRO);

        float xc = xd + 32f;
        g.retangulo(xc, y, 84f, 12f);
        g.codigoDeBarras(xc + 4f, y + 1.5f, 76f, 9f, d.chave());
        g.campo(xc, y + 12f, 84f, CAMPO, "CHAVE DE ACESSO", Formato.chave(d.chave()), Alinhamento.CENTRO, 8f);
        g.retangulo(xc, y + 12f + CAMPO, 84f, ALTURA_CABECALHO - 12f - CAMPO);
        g.paragrafo(xc + 2f, y + 22f, 80f, "Consulta de autenticidade no portal nacional da NF-e "
                + "www.nfe.fazenda.gov.br/portal ou no site da Sefaz Autorizadora", NORMAL, 7.5f, 3.3f, 3,
                Alinhamento.CENTRO);
    }

    // ---------------------------------------------------------------- corpo da primeira folha

    /** Y onde começa a seção de produtos na primeira folha (depende de haver duplicatas). */
    private static float inicioItens(DadosDanfe d) {
        float y = MARGEM + 20f + ALTURA_CABECALHO + 2 * CAMPO;
        y += TITULO + 3 * CAMPO;
        if (!d.duplicatas().isEmpty()) {
            y += TITULO + linhasDuplicatas(d) * 9f;
        }
        y += TITULO + 2 * CAMPO;
        y += TITULO + 3 * CAMPO;
        return y;
    }

    private static int linhasDuplicatas(DadosDanfe d) {
        return (d.duplicatas().size() + 5) / 6;
    }

    private static void corpo(Desenho g, DadosDanfe d) {
        float x = MARGEM;
        float y = MARGEM + 20f + ALTURA_CABECALHO;
        Participante e = d.emitente();

        g.campo(x, y, 112f, CAMPO, "NATUREZA DA OPERAÇÃO", d.naturezaOperacao());
        g.campo(x + 112f, y, 84f, CAMPO, "PROTOCOLO DE AUTORIZAÇÃO DE USO", d.protocolo() == null ? ""
                : d.protocolo() + " - " + Formato.dataHora(d.dataHoraProtocolo()), Alinhamento.CENTRO, 7.5f);
        y += CAMPO;
        float terco = LARGURA / 3;
        g.campo(x, y, terco, CAMPO, "INSCRIÇÃO ESTADUAL", e.inscricaoEstadual());
        g.campo(x + terco, y, terco, CAMPO, "INSCRIÇÃO ESTADUAL DO SUBST. TRIBUT.", e.inscricaoEstadualST());
        g.campo(x + 2 * terco, y, terco, CAMPO, "CNPJ", Formato.documento(e.documento()));
        y += CAMPO;

        y = destinatario(g, d, y);
        if (!d.duplicatas().isEmpty()) {
            y = duplicatas(g, d, y);
        }
        y = imposto(g, d.totais(), y);
        transporte(g, d.transporte(), y);
    }

    private static float destinatario(Desenho g, DadosDanfe d, float y) {
        float x = MARGEM;
        Participante p = d.destinatario() == null
                ? new Participante(null, null, null, null, null, null, null, null, null, null, null, null, null)
                : d.destinatario();
        g.titulo(x, y, "DESTINATÁRIO / REMETENTE");
        y += TITULO;
        g.campo(x, y, 120f, CAMPO, "NOME / RAZÃO SOCIAL", p.nome());
        g.campo(x + 120f, y, 46f, CAMPO, "CNPJ / CPF", Formato.documento(p.documento()), Alinhamento.CENTRO, 7.5f);
        g.campo(x + 166f, y, 30f, CAMPO, "DATA DA EMISSÃO", Formato.data(d.dataHoraEmissao()), Alinhamento.CENTRO,
                7.5f);
        y += CAMPO;
        String endereco = Formato.vazio(p.logradouro()) ? "" : texto(p.logradouro()) + ", " + texto(p.numero())
                + (Formato.vazio(p.complemento()) ? "" : " - " + p.complemento());
        g.campo(x, y, 96f, CAMPO, "ENDEREÇO", endereco);
        g.campo(x + 96f, y, 45f, CAMPO, "BAIRRO / DISTRITO", p.bairro());
        g.campo(x + 141f, y, 25f, CAMPO, "CEP", Formato.cep(p.cep()), Alinhamento.CENTRO, 7.5f);
        g.campo(x + 166f, y, 30f, CAMPO, "DATA DA SAÍDA/ENTRADA", Formato.data(d.dataHoraSaidaEntrada()),
                Alinhamento.CENTRO, 7.5f);
        y += CAMPO;
        g.campo(x, y, 70f, CAMPO, "MUNICÍPIO", p.municipio());
        g.campo(x + 70f, y, 10f, CAMPO, "UF", p.uf(), Alinhamento.CENTRO, 7.5f);
        g.campo(x + 80f, y, 36f, CAMPO, "FONE / FAX", Formato.telefone(p.telefone()));
        g.campo(x + 116f, y, 50f, CAMPO, "INSCRIÇÃO ESTADUAL", p.inscricaoEstadual());
        g.campo(x + 166f, y, 30f, CAMPO, "HORA DA SAÍDA/ENTRADA", Formato.hora(d.dataHoraSaidaEntrada()),
                Alinhamento.CENTRO, 7.5f);
        return y + CAMPO;
    }

    private static float duplicatas(Desenho g, DadosDanfe d, float y) {
        float x = MARGEM;
        g.titulo(x, y, "FATURA / DUPLICATAS");
        y += TITULO;
        float w = LARGURA / 6;
        List<Duplicata> dups = d.duplicatas();
        for (int i = 0; i < dups.size(); i++) {
            float xi = x + (i % 6) * w;
            float yi = y + (i / 6) * 9f;
            Duplicata dup = dups.get(i);
            g.retangulo(xi, yi, w, 9f);
            g.texto(xi + 1f, yi + 2.6f, w - 2f, "Núm.: " + texto(dup.numero()), NORMAL, 6f, Alinhamento.ESQUERDA);
            g.texto(xi + 1f, yi + 5.2f, w - 2f, "Venc.: " + Formato.data(dup.vencimento()), NORMAL, 6f,
                    Alinhamento.ESQUERDA);
            g.texto(xi + 1f, yi + 7.8f, w - 2f, "Valor: R$ " + dinheiro(dup.valor()), NORMAL, 6f,
                    Alinhamento.ESQUERDA);
        }
        return y + linhasDuplicatas(d) * 9f;
    }

    private static float imposto(Desenho g, Totais t, float y) {
        float x = MARGEM;
        g.titulo(x, y, "CÁLCULO DO IMPOSTO");
        y += TITULO;
        String[][] linhas = {
                {"BASE DE CÁLC. DO ICMS", t.vBC(), "VALOR DO ICMS", t.vICMS(), "BASE DE CÁLC. ICMS S.T.", t.vBCST(),
                        "VALOR DO ICMS SUBST.", t.vST(), "V. IMP. IMPORTAÇÃO", t.vII(), "V. ICMS UF REMET.",
                        t.vICMSUFRemet(), "V. FCP UF DEST.", t.vFCPUFDest(), "VALOR DO PIS", t.vPIS(),
                        "V. TOTAL PRODUTOS", t.vProd()},
                {"VALOR DO FRETE", t.vFrete(), "VALOR DO SEGURO", t.vSeg(), "DESCONTO", t.vDesc(),
                        "OUTRAS DESPESAS", t.vOutro(), "VALOR TOTAL IPI", t.vIPI(), "V. ICMS UF DEST.",
                        t.vICMSUFDest(), "V. TOT. TRIB.", t.vTotTrib(), "VALOR DA COFINS", t.vCOFINS(),
                        "V. TOTAL DA NOTA", t.vNF()}};
        float w = LARGURA / 9;
        for (String[] linha : linhas) {
            for (int i = 0; i < 9; i++) {
                String valor = linha[2 * i + 1];
                g.campo(x + i * w, y, w, CAMPO, linha[2 * i], dinheiro(Formato.vazio(valor) ? "0" : valor),
                        Alinhamento.DIREITA, 7.5f);
            }
            y += CAMPO;
        }
        return y;
    }

    private static void transporte(Desenho g, Transporte t, float y) {
        float x = MARGEM;
        Participante p = t == null ? null : t.transportador();
        g.titulo(x, y, "TRANSPORTADOR / VOLUMES TRANSPORTADOS");
        y += TITULO;
        g.campo(x, y, 62f, CAMPO, "NOME / RAZÃO SOCIAL", p == null ? "" : p.nome());
        g.campo(x + 62f, y, 32f, CAMPO, "FRETE POR CONTA", modalidadeFrete(t == null ? null : t.modalidadeFrete()));
        g.campo(x + 94f, y, 22f, CAMPO, "CÓDIGO ANTT", t == null ? "" : t.rntc());
        g.campo(x + 116f, y, 22f, CAMPO, "PLACA DO VEÍCULO", t == null ? "" : t.placa());
        g.campo(x + 138f, y, 10f, CAMPO, "UF", t == null ? "" : t.ufPlaca(), Alinhamento.CENTRO, 7.5f);
        g.campo(x + 148f, y, 48f, CAMPO, "CNPJ / CPF", p == null ? "" : Formato.documento(p.documento()));
        y += CAMPO;
        g.campo(x, y, 84f, CAMPO, "ENDEREÇO", p == null ? "" : p.logradouro());
        g.campo(x + 84f, y, 54f, CAMPO, "MUNICÍPIO", p == null ? "" : p.municipio());
        g.campo(x + 138f, y, 10f, CAMPO, "UF", p == null ? "" : p.uf(), Alinhamento.CENTRO, 7.5f);
        g.campo(x + 148f, y, 48f, CAMPO, "INSCRIÇÃO ESTADUAL", p == null ? "" : p.inscricaoEstadual());
        y += CAMPO;
        g.campo(x, y, 24f, CAMPO, "QUANTIDADE", t == null ? "" : Formato.decimal(t.quantidade(), 0, 0),
                Alinhamento.DIREITA, 7.5f);
        g.campo(x + 24f, y, 34f, CAMPO, "ESPÉCIE", t == null ? "" : t.especie());
        g.campo(x + 58f, y, 34f, CAMPO, "MARCA", t == null ? "" : t.marca());
        g.campo(x + 92f, y, 34f, CAMPO, "NUMERAÇÃO", t == null ? "" : t.numeracao());
        g.campo(x + 126f, y, 35f, CAMPO, "PESO BRUTO", t == null ? "" : Formato.decimal(t.pesoBruto(), 3, 3),
                Alinhamento.DIREITA, 7.5f);
        g.campo(x + 161f, y, 35f, CAMPO, "PESO LÍQUIDO", t == null ? "" : Formato.decimal(t.pesoLiquido(), 3, 3),
                Alinhamento.DIREITA, 7.5f);
    }

    static String modalidadeFrete(String codigo) {
        if (codigo == null) {
            return "";
        }
        return switch (codigo) {
            case "0" -> "0 - Remetente (CIF)";
            case "1" -> "1 - Destinatário (FOB)";
            case "2" -> "2 - Terceiros";
            case "3" -> "3 - Próprio Remetente";
            case "4" -> "4 - Próprio Destinatário";
            case "9" -> "9 - Sem Transporte";
            default -> codigo;
        };
    }

    // ---------------------------------------------------------------- produtos

    /** Um item já quebrado em linhas para a tabela de produtos. */
    record Linha(Item item, List<String> codigo, List<String> descricao) {

        static Linha de(Item item) {
            String descricao = texto(item.descricao())
                    + (Formato.vazio(item.informacoesAdicionais()) ? "" : " " + item.informacoesAdicionais());
            return new Linha(item, Desenho.quebrar(texto(item.codigo()), NORMAL, FONTE_ITEM, LARGURAS_ITENS[0] - 1.6f),
                    Desenho.quebrar(descricao, NORMAL, FONTE_ITEM, LARGURAS_ITENS[1] - 1.6f));
        }

        float altura() {
            return Math.max(1, Math.max(codigo.size(), descricao.size())) * LINHA_ITEM + 1f;
        }
    }

    private static void itens(Desenho g, DadosDanfe d, List<Linha> linhas, float y, float fim) {
        float x = MARGEM;
        g.titulo(x, y, "DADOS DOS PRODUTOS / SERVIÇOS");
        y += TITULO;
        g.retangulo(x, y, LARGURA, fim - y);
        g.linha(x, y + CABECALHO_ITENS, x + LARGURA, y + CABECALHO_ITENS);
        float xi = x;
        for (int c = 0; c < LARGURAS_ITENS.length; c++) {
            String rotulo = c == 3 && d.simplesNacional() ? "O/CSOSN" : ROTULOS_ITENS[c];
            g.paragrafo(xi + 0.4f, y + 0.6f, LARGURAS_ITENS[c] - 0.8f, rotulo, NORMAL, Desenho.TAMANHO_ROTULO, 2.2f, 2,
                    Alinhamento.CENTRO);
            if (c > 0) {
                g.linha(xi, y, xi, fim);
            }
            xi += LARGURAS_ITENS[c];
        }
        float yl = y + CABECALHO_ITENS;
        for (Linha l : linhas) {
            Item it = l.item();
            String[] valores = {null, null, texto(it.ncm()), texto(it.cst()), texto(it.cfop()), texto(it.unidade()),
                    Formato.quantidade(it.quantidade()), Formato.valorUnitario(it.valorUnitario()),
                    dinheiro(it.valorTotal()), dinheiro(it.baseIcms()), dinheiro(it.valorIcms()),
                    dinheiro(it.valorIpi()), Formato.aliquota(it.aliquotaIcms()), Formato.aliquota(it.aliquotaIpi())};
            float base = yl + 0.5f + FONTE_ITEM / (72f / 25.4f);
            xi = x;
            for (int c = 0; c < LARGURAS_ITENS.length; c++) {
                float w = LARGURAS_ITENS[c] - 1.6f;
                if (c < 2) {
                    List<String> partes = c == 0 ? l.codigo() : l.descricao();
                    for (int i = 0; i < partes.size(); i++) {
                        g.texto(xi + 0.8f, base + i * LINHA_ITEM, w, partes.get(i), NORMAL, FONTE_ITEM,
                                Alinhamento.ESQUERDA);
                    }
                } else {
                    g.texto(xi + 0.8f, base, w, valores[c], NORMAL, FONTE_ITEM, ALINHAMENTOS_ITENS[c]);
                }
                xi += LARGURAS_ITENS[c];
            }
            yl += l.altura();
        }
    }

    // ---------------------------------------------------------------- dados adicionais e marcas

    private static void adicionais(Desenho g, DadosDanfe d, float y) {
        float x = MARGEM;
        g.titulo(x, y, "DADOS ADICIONAIS");
        y += TITULO;
        String complementares = (d.homologacao() ? "NF-E EMITIDA EM AMBIENTE DE HOMOLOGAÇÃO - SEM VALOR FISCAL. "
                : "") + (Formato.vazio(d.informacoesFisco()) ? "" : "Inf. Fisco: " + d.informacoesFisco()
                + " ") + texto(d.informacoesComplementares());
        g.retangulo(x, y, 130f, ALTURA_ADICIONAIS);
        g.texto(x + 0.8f, y + 2.1f, "INFORMAÇÕES COMPLEMENTARES", NORMAL, Desenho.TAMANHO_ROTULO);
        g.paragrafo(x + 0.8f, y + 2.8f, 128.4f, complementares, NORMAL, 6.5f, 2.7f, 9, Alinhamento.ESQUERDA);
        g.retangulo(x + 130f, y, 66f, ALTURA_ADICIONAIS);
        g.texto(x + 130.8f, y + 2.1f, "RESERVADO AO FISCO", NORMAL, Desenho.TAMANHO_ROTULO);
    }

    private static void marcas(Desenho g, DadosDanfe d, boolean cancelada, float inicio, float fim) {
        float meio = (inicio + fim) / 2;
        if (cancelada) {
            g.marcaDagua(MARGEM + LARGURA / 2, meio - (d.homologacao() ? 30f : 0f), "CANCELADA", 64f);
        }
        if (d.homologacao()) {
            g.marcaDagua(MARGEM + LARGURA / 2, meio + (cancelada ? 30f : 0f), "SEM VALOR FISCAL", 44f);
        }
    }
}
