package br.com.sistemanfe.app;

import java.util.regex.Pattern;

/** Validação e normalização de CNPJ (numérico ou alfanumérico, NT 2025.001). */
public final class Documentos {

    private static final Pattern CNPJ = Pattern.compile("[0-9A-Z]{12}[0-9]{2}");
    private static final int[] PESOS = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private Documentos() {
    }

    /** Tira pontuação e espaços e passa para maiúsculas. */
    public static String normalizar(String documento) {
        return documento == null ? null : documento.replaceAll("[\\s./-]", "").toUpperCase();
    }

    /**
     * Confere o formato e os dois dígitos verificadores. Cada caractere vale o código ASCII menos 48 (os números
     * valem o próprio algarismo; as letras, de 17 a 42).
     */
    public static boolean cnpjValido(String cnpj) {
        if (cnpj == null || !CNPJ.matcher(cnpj).matches() || cnpj.chars().distinct().count() == 1) {
            return false;
        }
        return digito(cnpj, 12) == cnpj.charAt(12) - '0' && digito(cnpj, 13) == cnpj.charAt(13) - '0';
    }

    private static int digito(String cnpj, int tamanho) {
        int soma = 0;
        for (int i = 0; i < tamanho; i++) {
            soma += (cnpj.charAt(i) - '0') * PESOS[PESOS.length - tamanho + i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
