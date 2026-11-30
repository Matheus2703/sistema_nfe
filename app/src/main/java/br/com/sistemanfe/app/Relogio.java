package br.com.sistemanfe.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Relógio da aplicação no fuso do RS (os testes podem trocar por um fixo). */
@Configuration
class Relogio {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Bean
    Clock relogio() {
        return Clock.system(FUSO);
    }
}
