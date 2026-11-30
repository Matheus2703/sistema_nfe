package br.com.sistemanfe.app.usuario;

import br.com.sistemanfe.app.empresa.Empresa;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.Set;

/** Formulário de usuário. Na edição, a senha vazia mantém a atual. */
public class UsuarioForm {

    @Pattern(regexp = "[a-z0-9._-]{3,60}", message = "Login: de 3 a 60 caracteres (letras minúsculas, números, . _ -).")
    private String login;
    @NotBlank(message = "Informe o nome.")
    @Size(max = 120)
    private String nome;
    private String senha;
    private boolean administrador;
    private boolean ativo = true;
    private Set<Long> empresaIds = new HashSet<>();

    public static UsuarioForm de(Usuario u) {
        UsuarioForm f = new UsuarioForm();
        f.login = u.getLogin();
        f.nome = u.getNome();
        f.administrador = u.isAdministrador();
        f.ativo = u.isAtivo();
        u.getEmpresas().stream().map(Empresa::getId).forEach(f.empresaIds::add);
        return f;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    public boolean isAdministrador() {
        return administrador;
    }

    public void setAdministrador(boolean administrador) {
        this.administrador = administrador;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Set<Long> getEmpresaIds() {
        return empresaIds;
    }

    public void setEmpresaIds(Set<Long> empresaIds) {
        this.empresaIds = empresaIds == null ? new HashSet<>() : empresaIds;
    }
}
