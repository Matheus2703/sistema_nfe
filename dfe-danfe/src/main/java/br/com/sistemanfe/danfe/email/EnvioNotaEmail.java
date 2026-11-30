package br.com.sistemanfe.danfe.email;

import br.com.sistemanfe.danfe.DadosDanfe;
import br.com.sistemanfe.dfe.DfeException;
import jakarta.activation.DataHandler;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

/**
 * Envia a NF-e ao destinatário por e-mail: o XML ({@code nfeProc}, que é o documento fiscal) e o DANFE em PDF,
 * anexados.
 */
public final class EnvioNotaEmail {

    private static final String TIMEOUT_MS = "30000";

    private final ConfiguracaoSmtp config;
    private final Session sessao;

    public EnvioNotaEmail(ConfiguracaoSmtp config) {
        this.config = config;
        this.sessao = Session.getInstance(propriedades(config), config.usuario() == null ? null : new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(config.usuario(), config.senha() == null ? "" : config.senha());
            }
        });
    }

    static Properties propriedades(ConfiguracaoSmtp c) {
        Properties p = new Properties();
        p.put("mail.transport.protocol", "smtp");
        p.put("mail.smtp.host", c.host());
        p.put("mail.smtp.port", String.valueOf(c.porta()));
        p.put("mail.smtp.auth", String.valueOf(c.usuario() != null));
        p.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
        p.put("mail.smtp.timeout", TIMEOUT_MS);
        p.put("mail.smtp.writetimeout", TIMEOUT_MS);
        switch (c.seguranca()) {
            case STARTTLS -> {
                p.put("mail.smtp.starttls.enable", "true");
                p.put("mail.smtp.starttls.required", "true");
                p.put("mail.smtp.ssl.checkserveridentity", "true");
            }
            case SSL -> {
                p.put("mail.smtp.ssl.enable", "true");
                p.put("mail.smtp.ssl.checkserveridentity", "true");
            }
            case NENHUMA -> {
            }
        }
        return p;
    }

    /**
     * Monta a mensagem sem enviar.
     *
     * @param nfeProc o XML da nota como foi gravado (vai anexado sem alteração)
     * @param danfe   o PDF do DANFE
     */
    public MimeMessage montar(String para, DadosDanfe dados, String nfeProc, byte[] danfe) {
        try {
            MimeMessage msg = new MimeMessage(sessao);
            msg.setFrom(new InternetAddress(config.remetente()));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(para, true));
            msg.setSubject(assunto(dados), StandardCharsets.UTF_8.name());
            msg.setSentDate(new Date());

            MimeBodyPart corpo = new MimeBodyPart();
            corpo.setText(corpo(dados), StandardCharsets.UTF_8.name());

            MimeBodyPart xml = new MimeBodyPart();
            xml.setDataHandler(new DataHandler(new ByteArrayDataSource(nfeProc.getBytes(StandardCharsets.UTF_8),
                    "application/xml")));
            xml.setFileName(dados.chave() + "-procNFe.xml");

            MimeBodyPart pdf = new MimeBodyPart();
            pdf.setDataHandler(new DataHandler(new ByteArrayDataSource(danfe, "application/pdf")));
            pdf.setFileName(dados.chave() + "-danfe.pdf");

            MimeMultipart partes = new MimeMultipart();
            partes.addBodyPart(corpo);
            partes.addBodyPart(xml);
            partes.addBodyPart(pdf);
            msg.setContent(partes);
            msg.saveChanges();
            return msg;
        } catch (MessagingException e) {
            throw new DfeException("Erro ao montar o e-mail: " + e.getMessage(), e);
        }
    }

    /** Monta e envia. */
    public void enviar(String para, DadosDanfe dados, String nfeProc, byte[] danfe) {
        MimeMessage msg = montar(para, dados, nfeProc, danfe);
        try {
            Transport.send(msg);
        } catch (MessagingException e) {
            throw new DfeException("Erro ao enviar o e-mail por " + config.host() + ":" + config.porta() + ": "
                    + e.getMessage(), e);
        }
    }

    static String assunto(DadosDanfe d) {
        return (d.homologacao() ? "[HOMOLOGAÇÃO] " : "") + "NF-e nº " + Long.parseLong(d.numero()) + " - "
                + d.emitente().nome();
    }

    static String corpo(DadosDanfe d) {
        return "Olá,\n\n"
                + "Segue a Nota Fiscal Eletrônica nº " + Long.parseLong(d.numero()) + ", série " + d.serie()
                + ", emitida por " + d.emitente().nome() + ".\n\n"
                + "Chave de acesso: " + d.chave() + "\n"
                + (d.protocolo() == null ? "" : "Protocolo de autorização: " + d.protocolo() + "\n")
                + "\nEm anexo: o arquivo XML (documento fiscal, guarde-o) e o DANFE em PDF.\n"
                + "Consulte a autenticidade em https://www.nfe.fazenda.gov.br/portal pela chave de acesso.\n"
                + (d.homologacao() ? "\nATENÇÃO: nota emitida em ambiente de homologação, SEM VALOR FISCAL.\n" : "");
    }
}
