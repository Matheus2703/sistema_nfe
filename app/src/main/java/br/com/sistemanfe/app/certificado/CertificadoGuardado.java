package br.com.sistemanfe.app.certificado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/** Certificado A1 de uma empresa no cofre: metadados legíveis e o {@code .pfx} e a senha cifrados. */
@Entity
@Table(name = "certificado")
public class CertificadoGuardado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;
    @Column(nullable = false)
    private String titular;
    @Column(nullable = false)
    private String cnpj;
    @Column(nullable = false)
    private String emissor;
    @Column(name = "valido_desde", nullable = false)
    private OffsetDateTime validoDesde;
    @Column(name = "valido_ate", nullable = false)
    private OffsetDateTime validoAte;
    @Column(name = "pfx_cifrado", nullable = false)
    private byte[] pfxCifrado;
    @Column(name = "senha_cifrada", nullable = false)
    private byte[] senhaCifrada;
    @Column(name = "chave_cifrada", nullable = false)
    private byte[] chaveCifrada;
    @Column(nullable = false)
    private boolean ativo = true;
    @Column(name = "criado_em", nullable = false)
    private OffsetDateTime criadoEm = OffsetDateTime.now();
    @Column(name = "criado_por")
    private Long criadoPor;

    protected CertificadoGuardado() {
    }

    CertificadoGuardado(Long empresaId, String titular, String cnpj, String emissor, OffsetDateTime validoDesde,
                        OffsetDateTime validoAte, byte[] chaveCifrada, Long criadoPor) {
        this.empresaId = empresaId;
        this.titular = titular;
        this.cnpj = cnpj;
        this.emissor = emissor;
        this.validoDesde = validoDesde;
        this.validoAte = validoAte;
        this.chaveCifrada = chaveCifrada;
        this.criadoPor = criadoPor;
    }

    public long diasParaVencer(Clock relogio) {
        return Duration.between(OffsetDateTime.now(relogio), validoAte).toDays();
    }

    public boolean vencido(Clock relogio) {
        return OffsetDateTime.now(relogio).isAfter(validoAte);
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public String getTitular() {
        return titular;
    }

    public String getCnpj() {
        return cnpj;
    }

    public String getEmissor() {
        return emissor;
    }

    public OffsetDateTime getValidoDesde() {
        return validoDesde;
    }

    public OffsetDateTime getValidoAte() {
        return validoAte;
    }

    byte[] getPfxCifrado() {
        return pfxCifrado;
    }

    void setPfxCifrado(byte[] pfxCifrado) {
        this.pfxCifrado = pfxCifrado;
    }

    byte[] getSenhaCifrada() {
        return senhaCifrada;
    }

    void setSenhaCifrada(byte[] senhaCifrada) {
        this.senhaCifrada = senhaCifrada;
    }

    byte[] getChaveCifrada() {
        return chaveCifrada;
    }

    public boolean isAtivo() {
        return ativo;
    }

    void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }
}
