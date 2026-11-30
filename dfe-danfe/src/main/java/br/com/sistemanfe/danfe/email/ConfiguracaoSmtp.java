package br.com.sistemanfe.danfe.email;

import java.util.Map;
import java.util.Objects;

/**
 * Servidor de e-mail de saída (SMTP).
 *
 * @param usuario   nulo para servidor sem autenticação
 * @param remetente endereço que aparece no "De:" (normalmente o próprio usuário)
 */
public record ConfiguracaoSmtp(String host, int porta, String usuario, String senha, String remetente,
                               Seguranca seguranca) {

    /** Como proteger a conexão: STARTTLS (porta 587), SSL direto (porta 465) ou nada (só para testes). */
    public enum Seguranca { STARTTLS, SSL, NENHUMA }

    public ConfiguracaoSmtp {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(remetente, "remetente");
        Objects.requireNonNull(seguranca, "seguranca");
    }

    /**
     * Lê das variáveis {@code NFE_SMTP_HOST}, {@code NFE_SMTP_PORTA} (padrão 587), {@code NFE_SMTP_USUARIO},
     * {@code NFE_SMTP_SENHA}, {@code NFE_SMTP_REMETENTE} (padrão: o usuário) e {@code NFE_SMTP_SEGURANCA}
     * ({@code starttls}, {@code ssl} ou {@code nenhuma}; padrão {@code starttls}).
     *
     * @throws IllegalArgumentException se faltar o servidor ou o remetente
     */
    public static ConfiguracaoSmtp deVariaveis(Map<String, String> ambiente) {
        String host = ambiente.get("NFE_SMTP_HOST");
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Defina o servidor de e-mail na variável NFE_SMTP_HOST "
                    + "(e NFE_SMTP_USUARIO, NFE_SMTP_SENHA, NFE_SMTP_PORTA, NFE_SMTP_SEGURANCA).");
        }
        Seguranca seguranca = switch (ambiente.getOrDefault("NFE_SMTP_SEGURANCA", "starttls").strip().toLowerCase()) {
            case "starttls", "tls" -> Seguranca.STARTTLS;
            case "ssl" -> Seguranca.SSL;
            case "nenhuma" -> Seguranca.NENHUMA;
            default -> throw new IllegalArgumentException("NFE_SMTP_SEGURANCA deve ser starttls, ssl ou nenhuma.");
        };
        int portaPadrao = seguranca == Seguranca.SSL ? 465 : 587;
        int porta;
        try {
            porta = Integer.parseInt(ambiente.getOrDefault("NFE_SMTP_PORTA", String.valueOf(portaPadrao)).strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("NFE_SMTP_PORTA inválida: " + ambiente.get("NFE_SMTP_PORTA"));
        }
        String usuario = vazioParaNulo(ambiente.get("NFE_SMTP_USUARIO"));
        String remetente = vazioParaNulo(ambiente.getOrDefault("NFE_SMTP_REMETENTE", usuario));
        if (remetente == null) {
            throw new IllegalArgumentException("Defina o remetente em NFE_SMTP_REMETENTE (ou NFE_SMTP_USUARIO).");
        }
        return new ConfiguracaoSmtp(host.strip(), porta, usuario, ambiente.get("NFE_SMTP_SENHA"), remetente,
                seguranca);
    }

    private static String vazioParaNulo(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /** Sem a senha, para não aparecer em log. */
    @Override
    public String toString() {
        return "ConfiguracaoSmtp[" + host + ":" + porta + ", " + seguranca + ", usuario=" + usuario
                + ", remetente=" + remetente + "]";
    }
}
