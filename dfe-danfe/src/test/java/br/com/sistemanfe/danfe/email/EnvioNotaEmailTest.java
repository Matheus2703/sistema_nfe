package br.com.sistemanfe.danfe.email;

import br.com.sistemanfe.danfe.DadosDanfe;
import br.com.sistemanfe.danfe.GeradorDanfe;
import br.com.sistemanfe.danfe.LeitorNFeProc;
import br.com.sistemanfe.danfe.email.ConfiguracaoSmtp.Seguranca;
import br.com.sistemanfe.dfe.comum.Ambiente;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvioNotaEmailTest {

    private static final String XML = br.com.sistemanfe.danfe.NotaExemploPublica.nfeProc(Ambiente.HOMOLOGACAO);

    private static ConfiguracaoSmtp local(int porta) {
        return new ConfiguracaoSmtp("127.0.0.1", porta, null, null, "notas@empresa-ficticia.com.br",
                Seguranca.NENHUMA);
    }

    @Test
    void mensagemTemOXmlEODanfeAnexados() throws Exception {
        DadosDanfe d = LeitorNFeProc.ler(XML);
        byte[] pdf = GeradorDanfe.gerar(d, false);

        MimeMessage msg = new EnvioNotaEmail(local(25)).montar("cliente@exemplo.com", d, XML, pdf);
        // Ida e volta pelo formato de e-mail, como o destinatário recebe.
        ByteArrayOutputStream bruto = new ByteArrayOutputStream();
        msg.writeTo(bruto);
        MimeMessage lida = new MimeMessage(Session.getInstance(new Properties()),
                new ByteArrayInputStream(bruto.toByteArray()));

        assertThat(lida.getSubject()).isEqualTo("[HOMOLOGAÇÃO] NF-e nº 1234 - EMPRESA FICTÍCIA DE TESTE LTDA");
        Multipart partes = (Multipart) lida.getContent();
        assertThat(partes.getCount()).isEqualTo(3);
        assertThat((String) partes.getBodyPart(0).getContent()).contains(d.chave(), "SEM VALOR FISCAL");
        Part xml = partes.getBodyPart(1);
        assertThat(xml.getFileName()).isEqualTo(d.chave() + "-procNFe.xml");
        assertThat(new String(xml.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(XML);
        Part anexoPdf = partes.getBodyPart(2);
        assertThat(anexoPdf.getFileName()).isEqualTo(d.chave() + "-danfe.pdf");
        assertThat(anexoPdf.getInputStream().readAllBytes()).isEqualTo(pdf);
    }

    @Test
    void enviaPeloServidorSmtp() {
        DadosDanfe d = LeitorNFeProc.ler(XML);
        try (SmtpFalso smtp = new SmtpFalso()) {
            new EnvioNotaEmail(local(smtp.porta())).enviar("cliente@exemplo.com", d, XML, GeradorDanfe.gerar(d, false));

            assertThat(smtp.recebidas()).singleElement().satisfies(m -> {
                assertThat(m.de()).contains("notas@empresa-ficticia.com.br");
                assertThat(m.para()).singleElement().asString().contains("cliente@exemplo.com");
                assertThat(m.conteudo()).contains(d.chave() + "-procNFe.xml", d.chave() + "-danfe.pdf");
            });
        }
    }

    @Test
    void configuracaoPelasVariaveisDeAmbiente() {
        ConfiguracaoSmtp c = ConfiguracaoSmtp.deVariaveis(Map.of("NFE_SMTP_HOST", "smtp.exemplo.com",
                "NFE_SMTP_USUARIO", "notas@exemplo.com", "NFE_SMTP_SENHA", "segredo"));

        assertThat(c.porta()).isEqualTo(587);
        assertThat(c.seguranca()).isEqualTo(Seguranca.STARTTLS);
        assertThat(c.remetente()).isEqualTo("notas@exemplo.com");
        assertThat(c.toString()).doesNotContain("segredo");
        assertThat(EnvioNotaEmail.propriedades(c)).containsEntry("mail.smtp.starttls.required", "true")
                .containsEntry("mail.smtp.auth", "true");
        assertThat(ConfiguracaoSmtp.deVariaveis(Map.of("NFE_SMTP_HOST", "h", "NFE_SMTP_REMETENTE", "a@b.c",
                "NFE_SMTP_SEGURANCA", "ssl")).porta()).isEqualTo(465);
        assertThatThrownBy(() -> ConfiguracaoSmtp.deVariaveis(Map.of())).hasMessageContaining("NFE_SMTP_HOST");
        assertThatThrownBy(() -> ConfiguracaoSmtp.deVariaveis(Map.of("NFE_SMTP_HOST", "h")))
                .hasMessageContaining("NFE_SMTP_REMETENTE");
    }
}
