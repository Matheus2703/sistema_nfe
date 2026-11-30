package br.com.sistemanfe.cli;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Validações de uso que acontecem antes de abrir o certificado ou falar com a Sefaz. */
class MainTest {

    @Test
    void emitirSoEmHomologacao() {
        assertThat(Main.executar(new String[]{"emitir", "--ambiente", "producao", "--nota", "x", "--numero", "1"}))
                .isEqualTo(Main.USO);
    }

    @Test
    void emitirPedeNotaENumeroOuXml() {
        assertThat(Main.executar(new String[]{"emitir", "--nota", "x"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"emitir", "--xml", "a.xml", "--numero", "1"})).isEqualTo(Main.USO);
    }

    @Test
    void consultarPedeXmlOuChave() {
        assertThat(Main.executar(new String[]{"consultar"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"consultar", "--chave", "123", "--xml", "a.xml"})).isEqualTo(Main.USO);
    }

    @Test
    void chaveInvalidaERecusadaAntesDeAbrirOCertificado() {
        assertThat(Main.executar(new String[]{"consultar", "--chave", "1234"})).isEqualTo(Main.USO);
    }
}
