package br.com.sistemanfe.app.empresa;

import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.Emitente;
import br.com.sistemanfe.dfe.nfe.Endereco;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

/** Empresa emitente (um CNPJ). Os dados vão para o grupo {@code emit} das notas. */
@Entity
@Table(name = "empresa")
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 14)
    private String cnpj;
    @Column(name = "razao_social", nullable = false)
    private String razaoSocial;
    @Column(name = "nome_fantasia")
    private String nomeFantasia;
    @Column(name = "inscricao_estadual", nullable = false)
    private String inscricaoEstadual;
    @Column(nullable = false)
    private short crt = 1;
    @Column(nullable = false)
    private String logradouro;
    @Column(nullable = false)
    private String numero;
    private String complemento;
    @Column(nullable = false)
    private String bairro;
    @Column(name = "codigo_municipio", nullable = false)
    private String codigoMunicipio;
    @Column(nullable = false)
    private String municipio;
    @Column(nullable = false, length = 2)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String uf;
    @Column(nullable = false)
    private String cep;
    private String telefone;
    @Column(nullable = false)
    private short ambiente = 2;
    @Column(nullable = false)
    private boolean ativa = true;
    @Column(name = "criado_em", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime criadoEm;

    /** Dados do emitente para o {@code MontadorNFe}. */
    public Emitente comoEmitente() {
        return new Emitente(cnpj, razaoSocial, nomeFantasia, inscricaoEstadual,
                new Endereco(logradouro, numero, complemento, bairro, codigoMunicipio, municipio, UF.valueOf(uf), cep,
                        telefone));
    }

    public Ambiente ambienteSefaz() {
        return Ambiente.porCodigo(String.valueOf(ambiente));
    }

    public Long getId() {
        return id;
    }

    public String getCnpj() {
        return cnpj;
    }

    public void setCnpj(String cnpj) {
        this.cnpj = cnpj;
    }

    public String getRazaoSocial() {
        return razaoSocial;
    }

    public void setRazaoSocial(String razaoSocial) {
        this.razaoSocial = razaoSocial;
    }

    public String getNomeFantasia() {
        return nomeFantasia;
    }

    public void setNomeFantasia(String nomeFantasia) {
        this.nomeFantasia = nomeFantasia;
    }

    public String getInscricaoEstadual() {
        return inscricaoEstadual;
    }

    public void setInscricaoEstadual(String inscricaoEstadual) {
        this.inscricaoEstadual = inscricaoEstadual;
    }

    public short getCrt() {
        return crt;
    }

    public void setCrt(short crt) {
        this.crt = crt;
    }

    public String getLogradouro() {
        return logradouro;
    }

    public void setLogradouro(String logradouro) {
        this.logradouro = logradouro;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public String getComplemento() {
        return complemento;
    }

    public void setComplemento(String complemento) {
        this.complemento = complemento;
    }

    public String getBairro() {
        return bairro;
    }

    public void setBairro(String bairro) {
        this.bairro = bairro;
    }

    public String getCodigoMunicipio() {
        return codigoMunicipio;
    }

    public void setCodigoMunicipio(String codigoMunicipio) {
        this.codigoMunicipio = codigoMunicipio;
    }

    public String getMunicipio() {
        return municipio;
    }

    public void setMunicipio(String municipio) {
        this.municipio = municipio;
    }

    public String getUf() {
        return uf;
    }

    public void setUf(String uf) {
        this.uf = uf;
    }

    public String getCep() {
        return cep;
    }

    public void setCep(String cep) {
        this.cep = cep;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public short getAmbiente() {
        return ambiente;
    }

    public void setAmbiente(short ambiente) {
        this.ambiente = ambiente;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    /** Nome curto para telas: fantasia, se houver, senão a razão social. */
    public String getNomeExibicao() {
        return nomeFantasia == null || nomeFantasia.isBlank() ? razaoSocial : nomeFantasia;
    }
}
