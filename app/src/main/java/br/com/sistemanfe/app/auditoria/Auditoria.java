package br.com.sistemanfe.app.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Registro de uma ação relevante (quem, em qual empresa, o quê). Nunca guarda segredos. */
@Entity
@Table(name = "auditoria")
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "empresa_id")
    private Long empresaId;
    @Column(name = "usuario_id")
    private Long usuarioId;
    @Column(nullable = false)
    private String acao;
    private String detalhe;
    @Column(nullable = false)
    private OffsetDateTime em = OffsetDateTime.now();

    protected Auditoria() {
    }

    public Auditoria(Long empresaId, Long usuarioId, String acao, String detalhe) {
        this.empresaId = empresaId;
        this.usuarioId = usuarioId;
        this.acao = acao;
        this.detalhe = detalhe;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getAcao() {
        return acao;
    }

    public String getDetalhe() {
        return detalhe;
    }

    public OffsetDateTime getEm() {
        return em;
    }
}
