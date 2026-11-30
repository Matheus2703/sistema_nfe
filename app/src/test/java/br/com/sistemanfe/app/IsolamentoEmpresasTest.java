package br.com.sistemanfe.app;

import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, permissões e isolamento: um usuário só vê e escolhe as empresas a que está vinculado. */
class IsolamentoEmpresasTest extends TesteIntegracao {

    private Empresa alfa;
    private Empresa beta;
    private Usuario daAlfa;
    private Usuario admin;

    @BeforeEach
    void dados() {
        limparBanco();
        alfa = empresa("11222333000181", "ALFA COMERCIO LTDA");
        beta = empresa("11444777000161", "BETA INDUSTRIA LTDA");
        daAlfa = usuario("ana", false, alfa);
        admin = usuario("admin", true);
    }

    @Test
    void semLoginVaiParaATelaDeEntrada() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("Entrar")));
    }

    @Test
    void loginComSenhaCertaEErrada() throws Exception {
        mvc.perform(post("/login").param("username", "ana").param("password", "senha-de-teste-123").with(csrf()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/login").param("username", "ana").param("password", "errada").with(csrf()))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void usuarioComUmaEmpresaTrabalhaNelaDireto() throws Exception {
        mvc.perform(get("/").with(como(daAlfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ALFA COMERCIO LTDA")))
                .andExpect(content().string(not(containsString("BETA INDUSTRIA LTDA"))));
        mvc.perform(get("/empresas").with(como(daAlfa)))
                .andExpect(content().string(containsString("ALFA COMERCIO LTDA")))
                .andExpect(content().string(not(containsString("BETA INDUSTRIA LTDA"))));
    }

    @Test
    void naoEscolheEmpresaDeOutroNemPorEnderecoDireto() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        mvc.perform(post("/empresas/{id}/selecionar", beta.getId()).session(sessao).with(como(daAlfa)).with(csrf()))
                .andExpect(status().isNotFound());
        // Mesmo forçando a sessão, o acesso é conferido de novo e a empresa alheia é descartada.
        sessao.setAttribute("empresaAtualId", beta.getId());
        mvc.perform(get("/").session(sessao).with(como(daAlfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ALFA COMERCIO LTDA")))
                .andExpect(content().string(not(containsString("BETA INDUSTRIA LTDA"))));
    }

    @Test
    void administradorEscolheQualquerEmpresa() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        // Com duas empresas e nenhuma escolhida, o painel manda escolher.
        mvc.perform(get("/").session(sessao).with(como(admin))).andExpect(redirectedUrl("/empresas"));
        mvc.perform(post("/empresas/{id}/selecionar", beta.getId()).session(sessao).with(como(admin)).with(csrf()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").session(sessao).with(como(admin)))
                .andExpect(content().string(containsString("BETA INDUSTRIA LTDA")));
    }

    @Test
    void soAdministradorGerenciaUsuariosEEmpresas() throws Exception {
        mvc.perform(get("/usuarios").with(como(daAlfa))).andExpect(status().isForbidden());
        mvc.perform(get("/empresas/nova").with(como(daAlfa))).andExpect(status().isForbidden());
        mvc.perform(post("/empresas/{id}", alfa.getId()).with(como(daAlfa)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/usuarios").with(como(admin))).andExpect(status().isOk());
    }

    @Test
    void semTokenCsrfOPostERecusado() throws Exception {
        mvc.perform(post("/empresas/{id}/selecionar", alfa.getId()).with(como(daAlfa)))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioDesativadoPerdeOAcessoNaHora() throws Exception {
        daAlfa.setAtivo(false);
        usuarios.save(daAlfa);
        mvc.perform(get("/").with(como(daAlfa))).andExpect(status().isForbidden());
    }
}
