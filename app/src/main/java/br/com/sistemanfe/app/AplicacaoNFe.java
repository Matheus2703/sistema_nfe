package br.com.sistemanfe.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Aplicação web do emissor de NF-e: usuários, empresas, cofre de certificados, cadastros e emissão. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AplicacaoNFe {

    public static void main(String[] args) {
        SpringApplication.run(AplicacaoNFe.class, args);
    }
}
