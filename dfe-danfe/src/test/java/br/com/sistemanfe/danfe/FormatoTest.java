package br.com.sistemanfe.danfe;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FormatoTest {

    @Test
    void valoresNoFormatoBrasileiro() {
        assertThat(Formato.dinheiro("1234.5")).isEqualTo("1.234,50");
        assertThat(Formato.dinheiro(null)).isEmpty();
        assertThat(Formato.quantidade("2.0000")).isEqualTo("2,0000");
        assertThat(Formato.valorUnitario("10.5000000000")).isEqualTo("10,50");
        assertThat(Formato.valorUnitario("0.3333333333")).isEqualTo("0,3333333333");
        assertThat(Formato.aliquota("18.0000")).isEqualTo("18,00");
    }

    @Test
    void documentosChaveEDatas() {
        assertThat(Formato.documento("11222333000181")).isEqualTo("11.222.333/0001-81");
        assertThat(Formato.documento("12345678909")).isEqualTo("123.456.789-09");
        assertThat(Formato.cep("90000000")).isEqualTo("90000-000");
        assertThat(Formato.telefone("51999998888")).isEqualTo("(51) 99999-8888");
        assertThat(Formato.chave("43261129087696000117550010000000011140658711"))
                .isEqualTo("4326 1129 0876 9600 0117 5500 1000 0000 0111 4065 8711");
        assertThat(Formato.numeroNota("1")).isEqualTo("000.000.001");
        assertThat(Formato.serie("1")).isEqualTo("001");
        assertThat(Formato.data("2026-11-30T12:08:16-03:00")).isEqualTo("30/11/2026");
        assertThat(Formato.hora("2026-11-30T12:08:16-03:00")).isEqualTo("12:08:16");
        assertThat(Formato.data("2026-12-30")).isEqualTo("30/12/2026");
    }
}
