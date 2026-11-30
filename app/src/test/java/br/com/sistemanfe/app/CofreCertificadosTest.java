package br.com.sistemanfe.app;

import br.com.sistemanfe.app.certificado.CofreCertificados;
import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.usuario.Usuario;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/** Envio do certificado pela tela, guarda cifrada e abertura para uso. */
class CofreCertificadosTest extends TesteIntegracao {

    private static final char[] SENHA = "senha-do-pfx".toCharArray();

    @Autowired
    private CofreCertificados cofre;

    private Empresa alfa;
    private Empresa beta;
    private Usuario ana;

    @BeforeEach
    void dados() {
        limparBanco();
        alfa = empresa("11222333000181", "ALFA COMERCIO LTDA");
        beta = empresa("11444777000161", "BETA INDUSTRIA LTDA");
        ana = usuario("ana", false, alfa);
    }

    private static MockMultipartFile arquivo(byte[] pfx) {
        return new MockMultipartFile("arquivo", "certificado.pfx", "application/x-pkcs12", pfx);
    }

    @Test
    void guardaCifradoEAbreComOCnpjDaEmpresa() throws Exception {
        byte[] pfx = CertificadosTeste.pfx("ALFA COMERCIO LTDA", alfa.getCnpj(), SENHA, 365);

        mvc.perform(multipart("/certificado").file(arquivo(pfx)).param("senha", new String(SENHA))
                        .with(como(ana)).with(csrf()))
                .andExpect(redirectedUrl("/certificado"))
                .andExpect(flash().attribute("mensagem", containsString("guardado")));

        byte[] noBanco = jdbc.queryForObject("select pfx_cifrado from certificado where empresa_id = ?", byte[].class,
                alfa.getId());
        assertThat(noBanco).isNotEqualTo(pfx);
        assertThat(new String(jdbc.queryForObject("select senha_cifrada from certificado", byte[].class)))
                .doesNotContain(new String(SENHA));
        CertificadoA1 aberto = cofre.abrir(alfa.getId());
        assertThat(aberto.cnpj()).contains(alfa.getCnpj());
        mvc.perform(get("/certificado").with(como(ana)))
                .andExpect(content().string(containsString("ALFA COMERCIO LTDA:" + alfa.getCnpj())));
        assertThat(jdbc.queryForObject("select acao from auditoria where empresa_id = ?", String.class, alfa.getId()))
                .isEqualTo("CERTIFICADO_GUARDADO");
    }

    @Test
    void senhaErradaCertificadoDeOutroCnpjOuVencidoSaoRecusados() throws Exception {
        byte[] daAlfa = CertificadosTeste.pfx("ALFA", alfa.getCnpj(), SENHA, 365);
        mvc.perform(multipart("/certificado").file(arquivo(daAlfa)).param("senha", "errada").with(como(ana)).with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        byte[] daBeta = CertificadosTeste.pfx("BETA", beta.getCnpj(), SENHA, 365);
        mvc.perform(multipart("/certificado").file(arquivo(daBeta)).param("senha", new String(SENHA))
                        .with(como(ana)).with(csrf()))
                .andExpect(flash().attribute("erro", containsString(beta.getCnpj())));

        byte[] vencido = CertificadosTeste.pfx("ALFA", alfa.getCnpj(), SENHA, -1);
        mvc.perform(multipart("/certificado").file(arquivo(vencido)).param("senha", new String(SENHA))
                        .with(como(ana)).with(csrf()))
                .andExpect(flash().attribute("erro", containsString("venceu")));

        assertThat(jdbc.queryForObject("select count(*) from certificado", Integer.class)).isZero();
    }

    @Test
    void trocaDeCertificadoDeixaOAnteriorInativo() {
        cofre.guardar(alfa, CertificadosTeste.pfx("PRIMEIRO", alfa.getCnpj(), SENHA, 100), SENHA);
        cofre.guardar(alfa, CertificadosTeste.pfx("SEGUNDO", alfa.getCnpj(), SENHA, 300), SENHA);

        assertThat(jdbc.queryForObject("select count(*) from certificado where empresa_id = ?", Integer.class,
                alfa.getId())).isEqualTo(2);
        assertThat(cofre.ativo(alfa.getId()).orElseThrow().getTitular()).startsWith("SEGUNDO");
        assertThat(cofre.abrir(alfa.getId()).nomeTitular()).startsWith("SEGUNDO");
    }

    @Test
    void certificadoCopiadoParaOutraEmpresaNoBancoNaoAbre() {
        cofre.guardar(alfa, CertificadosTeste.pfx("ALFA", alfa.getCnpj(), SENHA, 365), SENHA);
        // Alguém com acesso ao banco copia o certificado da ALFA para a BETA.
        jdbc.update("insert into certificado (empresa_id, titular, cnpj, emissor, valido_desde, valido_ate, "
                + "pfx_cifrado, senha_cifrada, chave_cifrada) select ?, titular, cnpj, emissor, valido_desde, "
                + "valido_ate, pfx_cifrado, senha_cifrada, chave_cifrada from certificado where empresa_id = ?",
                beta.getId(), alfa.getId());

        assertThatThrownBy(() -> cofre.abrir(beta.getId())).hasMessageContaining("decifrar");
    }

    @Test
    void usuarioSoVeOCertificadoDaPropriaEmpresa() throws Exception {
        cofre.guardar(beta, CertificadosTeste.pfx("BETA INDUSTRIA", beta.getCnpj(), SENHA, 365), SENHA);

        mvc.perform(get("/certificado").with(como(ana)))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("BETA INDUSTRIA"))))
                .andExpect(content().string(containsString("Enviar certificado")));
    }
}
