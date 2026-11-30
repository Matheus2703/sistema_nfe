package br.com.sistemanfe.cli;

import br.com.sistemanfe.dfe.comum.FormaEmissao;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.evento.TipoEvento;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;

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

    @Test
    void eventosPedemOArquivoDaNotaEOTexto() {
        assertThat(Main.executar(new String[]{"cancelar", "--xml", "a.xml"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"cancelar", "--justificativa", "motivo do cancelamento"}))
                .isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"cce", "--xml", "a.xml"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"evento"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"cancelar", "--xml", "nao-existe.xml", "--justificativa",
                "motivo do cancelamento"})).isEqualTo(Main.USO);
    }

    @Test
    void danfeEEmailPedemOArquivoDaNota() {
        assertThat(Main.executar(new String[]{"danfe"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"danfe", "--xml", "nao-existe.xml"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"email", "--xml", "a.xml"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"email", "--para", "a@b.c"})).isEqualTo(Main.USO);
    }

    @Test
    void inutilizarValidaFaixaEAmbienteAntesDeAbrirOCertificado() {
        assertThat(Main.executar(new String[]{"inutilizar", "--serie", "1", "--inicio", "5"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"inutilizar", "--serie", "1", "--inicio", "5", "--fim", "3",
                "--justificativa", "numeracao pulada no teste"})).isEqualTo(Main.USO);
        assertThat(Main.executar(new String[]{"inutilizar", "--ambiente", "producao", "--serie", "1", "--inicio",
                "5", "--fim", "5", "--justificativa", "numeracao pulada no teste"})).isEqualTo(Main.USO);
    }

    @Test
    void proximaSequenciaDaCartaDeCorrecaoVemDosArquivosGravados(@TempDir Path pasta) throws IOException {
        ChaveAcesso chave = ChaveAcesso.gerar(UF.RS, YearMonth.of(2026, 11), "11222333000181", ModeloDocumento.NFE,
                1, 1, FormaEmissao.NORMAL);

        assertThat(Main.proximaSequencia(pasta, chave, TipoEvento.CARTA_CORRECAO)).isEqualTo(1);
        Files.writeString(pasta.resolve(chave.valor() + "-procEvento-110110-01.xml"), "x");
        Files.writeString(pasta.resolve(chave.valor() + "-procEvento-110110-03.xml"), "x");
        Files.writeString(pasta.resolve(chave.valor() + "-procEvento-110111-01.xml"), "x");
        Files.writeString(pasta.resolve(chave.valor() + "-evento-110110-04.xml"), "x");

        assertThat(Main.proximaSequencia(pasta, chave, TipoEvento.CARTA_CORRECAO)).isEqualTo(4);
        assertThat(Main.proximaSequencia(pasta.resolve("nao-existe"), chave, TipoEvento.CARTA_CORRECAO))
                .isEqualTo(1);
    }
}
