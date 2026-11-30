package br.com.sistemanfe.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração própria da aplicação ({@code nfe.*} no {@code application.yml}, normalmente vinda de variáveis de
 * ambiente).
 *
 * @param chaveMestra  chave AES-256 em Base64 que protege os certificados no banco ({@code NFE_CHAVE_MESTRA});
 *                     obrigatória, sem valor padrão
 * @param truststore   cadeia ICP-Brasil para confiar nos servidores da Sefaz
 * @param admin        primeiro administrador, criado só se o banco não tiver usuários
 */
@ConfigurationProperties(prefix = "nfe")
public record ConfiguracaoNFe(String chaveMestra, Truststore truststore, Admin admin) {

    /** @param caminho arquivo {@code .p12}/{@code .jks}; vazio para usar só a confiança padrão do Java */
    public record Truststore(String caminho, String senha) {
    }

    public record Admin(String login, String senha) {
    }
}
