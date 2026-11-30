package br.com.sistemanfe.app.empresa;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Dados do formulário de empresa. */
public class EmpresaForm {

    @NotBlank(message = "Informe o CNPJ.")
    private String cnpj;
    @NotBlank(message = "Informe a razão social.")
    @Size(min = 2, max = 60, message = "A razão social deve ter de 2 a 60 caracteres.")
    private String razaoSocial;
    @Size(max = 60, message = "O nome fantasia deve ter até 60 caracteres.")
    private String nomeFantasia;
    @NotBlank(message = "Informe a inscrição estadual.")
    @Pattern(regexp = "[0-9./-]{2,18}", message = "A inscrição estadual deve ter só números.")
    private String inscricaoEstadual;
    @Pattern(regexp = "[14]", message = "Regime inválido.")
    private String crt = "1";
    @NotBlank(message = "Informe o logradouro.")
    @Size(max = 60)
    private String logradouro;
    @NotBlank(message = "Informe o número (ou S/N).")
    @Size(max = 60)
    private String numero;
    @Size(max = 60)
    private String complemento;
    @NotBlank(message = "Informe o bairro.")
    @Size(max = 60)
    private String bairro;
    @Pattern(regexp = "[0-9]{7}", message = "O código do município (IBGE) tem 7 dígitos.")
    private String codigoMunicipio;
    @NotBlank(message = "Informe o município.")
    @Size(max = 60)
    private String municipio;
    @Pattern(regexp = "[A-Z]{2}", message = "Informe a UF.")
    private String uf = "RS";
    @Pattern(regexp = "[0-9]{5}-?[0-9]{3}", message = "O CEP tem 8 dígitos.")
    private String cep;
    @Pattern(regexp = "|[0-9() -]{6,20}", message = "Telefone inválido.")
    private String telefone;
    @Pattern(regexp = "[12]", message = "Ambiente inválido.")
    private String ambiente = "2";
    private boolean ativa = true;

    public static EmpresaForm de(Empresa e) {
        EmpresaForm f = new EmpresaForm();
        f.cnpj = e.getCnpj();
        f.razaoSocial = e.getRazaoSocial();
        f.nomeFantasia = e.getNomeFantasia();
        f.inscricaoEstadual = e.getInscricaoEstadual();
        f.crt = String.valueOf(e.getCrt());
        f.logradouro = e.getLogradouro();
        f.numero = e.getNumero();
        f.complemento = e.getComplemento();
        f.bairro = e.getBairro();
        f.codigoMunicipio = e.getCodigoMunicipio();
        f.municipio = e.getMunicipio();
        f.uf = e.getUf();
        f.cep = e.getCep();
        f.telefone = e.getTelefone();
        f.ambiente = String.valueOf(e.getAmbiente());
        f.ativa = e.isAtiva();
        return f;
    }

    /** Copia para a entidade, já normalizado (sem pontuação, maiúsculas onde a NF-e pede). */
    public void copiarPara(Empresa e) {
        e.setCnpj(br.com.sistemanfe.app.Documentos.normalizar(cnpj));
        e.setRazaoSocial(texto(razaoSocial));
        e.setNomeFantasia(vazioParaNulo(texto(nomeFantasia)));
        e.setInscricaoEstadual(inscricaoEstadual.replaceAll("\\D", ""));
        e.setCrt(Short.parseShort(crt));
        e.setLogradouro(texto(logradouro));
        e.setNumero(texto(numero));
        e.setComplemento(vazioParaNulo(texto(complemento)));
        e.setBairro(texto(bairro));
        e.setCodigoMunicipio(codigoMunicipio);
        e.setMunicipio(texto(municipio));
        e.setUf(uf);
        e.setCep(cep.replace("-", ""));
        e.setTelefone(vazioParaNulo(telefone == null ? null : telefone.replaceAll("\\D", "")));
        e.setAmbiente(Short.parseShort(ambiente));
        e.setAtiva(ativa);
    }

    private static String texto(String s) {
        return s == null ? null : s.strip().replaceAll("\\s+", " ");
    }

    private static String vazioParaNulo(String s) {
        return s == null || s.isBlank() ? null : s;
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

    public String getCrt() {
        return crt;
    }

    public void setCrt(String crt) {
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

    public String getAmbiente() {
        return ambiente;
    }

    public void setAmbiente(String ambiente) {
        this.ambiente = ambiente;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }
}
