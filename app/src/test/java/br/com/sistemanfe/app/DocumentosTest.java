package br.com.sistemanfe.app;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentosTest {

    @Test
    void cnpjNumericoEAlfanumerico() {
        assertThat(Documentos.cnpjValido("11222333000181")).isTrue();
        assertThat(Documentos.cnpjValido(Documentos.normalizar("29.087.696/0001-17"))).isTrue();
        assertThat(Documentos.cnpjValido("11222333000182")).isFalse();
        assertThat(Documentos.cnpjValido("11111111111111")).isFalse();
        // Exemplo da NT Conjunta 2025.001 (CNPJ alfanumérico).
        assertThat(Documentos.cnpjValido("12ABC34501DE35")).isTrue();
        assertThat(Documentos.cnpjValido("12ABC34501DE36")).isFalse();
        assertThat(Documentos.cnpjValido("123")).isFalse();
    }
}
