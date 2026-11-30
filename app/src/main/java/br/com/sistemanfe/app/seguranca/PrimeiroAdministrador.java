package br.com.sistemanfe.app.seguranca;

import br.com.sistemanfe.app.ConfiguracaoNFe;
import br.com.sistemanfe.app.usuario.Usuario;
import br.com.sistemanfe.app.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Na primeira subida (banco sem usuários), cria o administrador com o login e a senha das variáveis
 * {@code NFE_ADMIN_LOGIN} e {@code NFE_ADMIN_SENHA}. A senha nunca vai para o log.
 */
@Component
class PrimeiroAdministrador implements ApplicationRunner {

    static final int TAMANHO_MINIMO_SENHA = 10;
    private static final Logger LOG = LoggerFactory.getLogger(PrimeiroAdministrador.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final ConfiguracaoNFe config;

    PrimeiroAdministrador(UsuarioRepository usuarios, PasswordEncoder codificador, ConfiguracaoNFe config) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.config = config;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) {
            return;
        }
        ConfiguracaoNFe.Admin admin = config.admin();
        String senha = admin == null ? null : admin.senha();
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            LOG.warn("Banco sem usuários. Defina NFE_ADMIN_SENHA (pelo menos {} caracteres) e reinicie para criar o "
                    + "administrador.", TAMANHO_MINIMO_SENHA);
            return;
        }
        String login = admin.login() == null || admin.login().isBlank() ? "admin" : admin.login().strip();
        usuarios.save(new Usuario(login, "Administrador", codificador.encode(senha), true));
        LOG.info("Administrador '{}' criado. Já pode remover NFE_ADMIN_SENHA do ambiente.", login);
    }
}
