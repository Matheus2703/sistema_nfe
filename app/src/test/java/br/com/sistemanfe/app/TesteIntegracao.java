package br.com.sistemanfe.app;

import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.empresa.EmpresaRepository;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import br.com.sistemanfe.app.usuario.Usuario;
import br.com.sistemanfe.app.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Base dos testes de integração: a aplicação inteira contra um PostgreSQL de verdade (Testcontainers) e o MockMvc com a segurança ligada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "nfe.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "nfe.truststore.caminho=",
        "nfe.admin.senha="
})
public abstract class TesteIntegracao {

    /** Um container só para todos os testes (o contexto do Spring fica em cache entre as classes). */
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected EmpresaRepository empresas;
    @Autowired
    protected UsuarioRepository usuarios;
    @Autowired
    protected PasswordEncoder codificador;
    @Autowired
    protected JdbcTemplate jdbc;

    /** Apaga os dados entre os testes (a estrutura fica). */
    protected void limparBanco() {
        jdbc.execute("truncate auditoria, certificado, usuario_empresa, usuario, empresa restart identity cascade");
    }

    protected Empresa empresa(String cnpj, String razao) {
        Empresa e = new Empresa();
        e.setCnpj(cnpj);
        e.setRazaoSocial(razao);
        e.setInscricaoEstadual("1234567890");
        e.setLogradouro("RUA DE TESTE");
        e.setNumero("1");
        e.setBairro("CENTRO");
        e.setCodigoMunicipio("4314902");
        e.setMunicipio("PORTO ALEGRE");
        e.setUf("RS");
        e.setCep("90000000");
        return empresas.save(e);
    }

    protected Usuario usuario(String login, boolean admin, Empresa... acessa) {
        Usuario u = new Usuario(login, "Usuário " + login, codificador.encode("senha-de-teste-123"), admin);
        for (Empresa e : acessa) {
            u.getEmpresas().add(e);
        }
        return usuarios.save(u);
    }

    protected static RequestPostProcessor como(Usuario u) {
        return user(UsuarioLogado.de(u));
    }
}
