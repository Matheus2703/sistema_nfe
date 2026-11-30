package br.com.sistemanfe.app.seguranca;

import br.com.sistemanfe.app.usuario.Usuario;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** O usuário autenticado, como o Spring Security o guarda na sessão (sem entidades JPA). */
public record UsuarioLogado(Long id, String login, String nome, String senhaHash, boolean administrador,
                            boolean ativo) implements UserDetails {

    public static UsuarioLogado de(Usuario u) {
        return new UsuarioLogado(u.getId(), u.getLogin(), u.getNome(), u.getSenhaHash(), u.isAdministrador(),
                u.isAtivo());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return administrador
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USUARIO"))
                : List.of(new SimpleGrantedAuthority("ROLE_USUARIO"));
    }

    @Override
    public String getPassword() {
        return senhaHash;
    }

    @Override
    public String getUsername() {
        return login;
    }

    @Override
    public boolean isEnabled() {
        return ativo;
    }

    /** Sem o hash da senha. */
    @Override
    public String toString() {
        return "UsuarioLogado[" + id + ", " + login + (administrador ? ", admin" : "") + "]";
    }
}
