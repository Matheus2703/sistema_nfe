package br.com.sistemanfe.danfe;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Formatação brasileira dos campos do DANFE. Valores nulos ou vazios viram texto vazio. */
final class Formato {

    private static final Locale BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Formato() {
    }

    /** {@code 1234.5} → {@code 1.234,50}. */
    static String dinheiro(String valor) {
        return decimal(valor, 2, 2);
    }

    /** Quantidade com 4 casas, como no XML ({@code qCom}). */
    static String quantidade(String valor) {
        return decimal(valor, 4, 4);
    }

    /** Valor unitário: pelo menos 2 casas, e até 10 se o XML trouxer. */
    static String valorUnitario(String valor) {
        return decimal(valor, 2, 10);
    }

    /** Alíquota: {@code 18.0000} → {@code 18,00}. */
    static String aliquota(String valor) {
        return decimal(valor, 2, 4);
    }

    static String decimal(String valor, int minimo, int maximo) {
        if (vazio(valor)) {
            return "";
        }
        DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(BR));
        f.setMinimumFractionDigits(minimo);
        f.setMaximumFractionDigits(maximo);
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f.format(new BigDecimal(valor.strip()));
    }

    /** CNPJ ou CPF com máscara; outro tamanho (ex.: estrangeiro) fica como está. */
    static String documento(String doc) {
        if (vazio(doc)) {
            return "";
        }
        if (doc.length() == 14) {
            return doc.substring(0, 2) + "." + doc.substring(2, 5) + "." + doc.substring(5, 8) + "/"
                    + doc.substring(8, 12) + "-" + doc.substring(12);
        }
        if (doc.length() == 11) {
            return doc.substring(0, 3) + "." + doc.substring(3, 6) + "." + doc.substring(6, 9) + "-"
                    + doc.substring(9);
        }
        return doc;
    }

    static String cep(String cep) {
        return vazio(cep) || cep.length() != 8 ? texto(cep) : cep.substring(0, 5) + "-" + cep.substring(5);
    }

    static String telefone(String fone) {
        if (vazio(fone)) {
            return "";
        }
        return switch (fone.length()) {
            case 10 -> "(" + fone.substring(0, 2) + ") " + fone.substring(2, 6) + "-" + fone.substring(6);
            case 11 -> "(" + fone.substring(0, 2) + ") " + fone.substring(2, 7) + "-" + fone.substring(7);
            default -> fone;
        };
    }

    /** Chave em grupos de 4 dígitos. */
    static String chave(String chave) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chave.length(); i += 4) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(chave, i, Math.min(i + 4, chave.length()));
        }
        return sb.toString();
    }

    /** Número da nota com 9 dígitos em grupos: {@code 1} → {@code 000.000.001}. */
    static String numeroNota(String numero) {
        String n = String.format("%09d", Long.parseLong(numero));
        return n.substring(0, 3) + "." + n.substring(3, 6) + "." + n.substring(6);
    }

    static String serie(String serie) {
        return String.format("%03d", Integer.parseInt(serie));
    }

    /** {@code 2026-11-30T12:08:16-03:00} → {@code 30/11/2026}; uma data simples ({@code 2026-12-30}) também. */
    static String data(String dataHora) {
        if (vazio(dataHora)) {
            return "";
        }
        if (dataHora.length() == 10) {
            return dataHora.substring(8, 10) + "/" + dataHora.substring(5, 7) + "/" + dataHora.substring(0, 4);
        }
        try {
            return DATA.format(OffsetDateTime.parse(dataHora));
        } catch (DateTimeParseException e) {
            return dataHora;
        }
    }

    static String hora(String dataHora) {
        if (vazio(dataHora) || dataHora.length() == 10) {
            return "";
        }
        try {
            return HORA.format(OffsetDateTime.parse(dataHora));
        } catch (DateTimeParseException e) {
            return "";
        }
    }

    static String dataHora(String dataHora) {
        return vazio(dataHora) ? "" : data(dataHora) + " " + hora(dataHora);
    }

    static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
