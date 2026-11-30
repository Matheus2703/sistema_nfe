package br.com.sistemanfe.app;

import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cadastro de empresas e usuários pelo administrador. */
class CadastrosTest extends TesteIntegracao {

    private Usuario admin;

    @BeforeEach
    void dados() {
        limparBanco();
        admin = usuario("admin", true);
    }

    private MockHttpServletRequestBuilder novaEmpresa(String cnpj) {
        return post("/empresas").with(como(admin)).with(csrf())
                .param("cnpj", cnpj).param("razaoSocial", "  EMPRESA   NOVA LTDA ").param("inscricaoEstadual", "123/4567890")
                .param("crt", "1").param("logradouro", "AV TESTE").param("numero", "10").param("bairro", "CENTRO")
                .param("codigoMunicipio", "4314902").param("municipio", "PORTO ALEGRE").param("uf", "RS")
                .param("cep", "90000-000").param("telefone", "(51) 3333-4444").param("ambiente", "2")
                .param("ativa", "true");
    }

    @Test
    void cadastraEmpresaNormalizandoOsCampos() throws Exception {
        mvc.perform(novaEmpresa("11.222.333/0001-81")).andExpect(redirectedUrl("/empresas"));

        Empresa e = empresas.findAll().get(0);
        assertThat(e.getCnpj()).isEqualTo("11222333000181");
        assertThat(e.getRazaoSocial()).isEqualTo("EMPRESA NOVA LTDA");
        assertThat(e.getInscricaoEstadual()).isEqualTo("1234567890");
        assertThat(e.getCep()).isEqualTo("90000000");
        assertThat(e.getTelefone()).isEqualTo("5133334444");
        assertThat(jdbc.queryForObject("select acao from auditoria", String.class)).isEqualTo("EMPRESA_CRIADA");
    }

    @Test
    void cnpjInvalidoOuRepetidoVoltaParaOFormulario() throws Exception {
        mvc.perform(novaEmpresa("11222333000182")).andExpect(status().isOk())
                .andExpect(content().string(containsString("CNPJ inválido")));
        mvc.perform(novaEmpresa("11222333000181")).andExpect(redirectedUrl("/empresas"));
        mvc.perform(novaEmpresa("11222333000181")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe uma empresa com este CNPJ")));
        assertThat(empresas.count()).isEqualTo(1);
    }

    @Test
    void criaUsuarioComEmpresasESenhaCifrada() throws Exception {
        Empresa alfa = empresa("11222333000181", "ALFA");

        mvc.perform(post("/usuarios").with(como(admin)).with(csrf()).param("login", "bruno").param("nome", "Bruno")
                        .param("senha", "uma-senha-longa").param("ativo", "true")
                        .param("empresaIds", String.valueOf(alfa.getId())))
                .andExpect(redirectedUrl("/usuarios"));

        Usuario u = usuarios.findByLogin("bruno").orElseThrow();
        assertThat(u.getSenhaHash()).startsWith("$2").doesNotContain("uma-senha-longa");
        assertThat(u.getEmpresas()).extracting(Empresa::getId).containsExactly(alfa.getId());
    }

    @Test
    void senhaCurtaELoginRepetidoSaoRecusados() throws Exception {
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf()).param("login", "carla").param("nome", "Carla")
                        .param("senha", "curta"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("pelo menos 10")));
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf()).param("login", "admin").param("nome", "Outro")
                        .param("senha", "uma-senha-longa"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Já existe um usuário")));
    }

    @Test
    void administradorNaoTiraOProprioAcesso() throws Exception {
        mvc.perform(post("/usuarios/{id}", admin.getId()).with(como(admin)).with(csrf()).param("nome", "Admin")
                        .param("administrador", "false").param("ativo", "true"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("seu próprio acesso")));
        assertThat(usuarios.findById(admin.getId()).orElseThrow().isAdministrador()).isTrue();
    }
}
