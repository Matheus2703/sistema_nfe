package br.com.sistemanfe.app.certificado;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CifraEnvelopeTest {

    static final String CHAVE = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String OUTRA_CHAVE = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII));

    @Test
    void cifraEDecifraComAChaveDeDados() {
        CifraEnvelope c = new CifraEnvelope(CHAVE);
        byte[] chave = c.novaChaveDeDados("empresa:1");
        byte[] segredo = "conteudo do pfx".getBytes(StandardCharsets.UTF_8);

        byte[] cifrado = c.cifrar(chave, "empresa:1", segredo, "pfx");

        assertThat(cifrado).isNotEqualTo(segredo).hasSizeGreaterThan(segredo.length);
        assertThat(c.decifrar(chave, "empresa:1", cifrado, "pfx")).isEqualTo(segredo);
        // IV novo a cada vez: o mesmo segredo nunca gera o mesmo texto cifrado.
        assertThat(c.cifrar(chave, "empresa:1", segredo, "pfx")).isNotEqualTo(cifrado);
    }

    @Test
    void naoDecifraEmOutraEmpresaOutroCampoOuComOutraChaveMestra() {
        CifraEnvelope c = new CifraEnvelope(CHAVE);
        byte[] chave = c.novaChaveDeDados("empresa:1");
        byte[] cifrado = c.cifrar(chave, "empresa:1", new byte[]{1, 2, 3}, "pfx");

        assertThatThrownBy(() -> c.decifrar(chave, "empresa:2", cifrado, "pfx"))
                .isInstanceOf(CifraEnvelope.CofreException.class);
        assertThatThrownBy(() -> c.decifrar(chave, "empresa:1", cifrado, "senha"))
                .isInstanceOf(CifraEnvelope.CofreException.class);
        assertThatThrownBy(() -> new CifraEnvelope(OUTRA_CHAVE).decifrar(chave, "empresa:1", cifrado, "pfx"))
                .isInstanceOf(CifraEnvelope.CofreException.class);
        cifrado[cifrado.length - 1] ^= 1;
        assertThatThrownBy(() -> c.decifrar(chave, "empresa:1", cifrado, "pfx"))
                .isInstanceOf(CifraEnvelope.CofreException.class);
    }

    @Test
    void chaveMestraAusenteOuDeTamanhoErradoImpedeASubida() {
        assertThatThrownBy(() -> new CifraEnvelope("")).hasMessageContaining("NFE_CHAVE_MESTRA");
        assertThatThrownBy(() -> new CifraEnvelope("@@@")).hasMessageContaining("Base64");
        assertThatThrownBy(() -> new CifraEnvelope(Base64.getEncoder().encodeToString(new byte[16])))
                .hasMessageContaining("32 bytes");
    }
}
