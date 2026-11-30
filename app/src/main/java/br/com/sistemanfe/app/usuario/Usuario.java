package br.com.sistemanfe.app.usuario;

import br.com.sistemanfe.app.empresa.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.HashSet;
import java.util.Set;

/**
 * Usuário da aplicação. O administrador gerencia usuários e empresas e acessa todas as empresas; os demais só as
 * empresas a que estão vinculados.
 */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String login;
    @Column(nullable = false)
    private String nome;
    @Column(name = "senha_hash", nullable = false)
    private String senhaHash;
    @Column(nullable = false)
    private boolean administrador;
    @Column(nullable = false)
    private boolean ativo = true;

    @ManyToMany
    @JoinTable(name = "usuario_empresa", joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "empresa_id"))
    private Set<Empresa> empresas = new HashSet<>();

    protected Usuario() {
    }

    public Usuario(String login, String nome, String senhaHash, boolean administrador) {
        this.login = login;
        this.nome = nome;
        this.senhaHash = senhaHash;
        this.administrador = administrador;
    }

    /** O administrador acessa todas as empresas. */
    public boolean acessa(Long empresaId) {
        return administrador || empresas.stream().anyMatch(e -> e.getId().equals(empresaId));
    }

    public Long getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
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

    public Set<Empresa> getEmpresas() {
        return empresas;
    }
}
