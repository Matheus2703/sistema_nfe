package br.com.sistemanfe.app.certificado;

import br.com.sistemanfe.app.ConfiguracaoNFe;
import br.com.sistemanfe.app.auditoria.RegistroAuditoria;
import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.assinatura.AssinadorXml;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;

/**
 * Guarda e abre os certificados A1 das empresas.
 *
 * <p>Ao guardar, o {@code .pfx} é aberto com a senha (senha errada ou arquivo inválido são recusados na hora) e o
 * CNPJ do certificado é conferido com o da empresa. O {@code .pfx} e a senha ficam cifrados no banco
 * ({@link CifraEnvelope}); só são decifrados em memória, para assinar e conectar na Sefaz.
 */
@Service
public class CofreCertificados {

    private final CertificadoRepository repositorio;
    private final CifraEnvelope cifra;
    private final RegistroAuditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    public CofreCertificados(CertificadoRepository repositorio, ConfiguracaoNFe config, RegistroAuditoria auditoria,
                             ApplicationEventPublisher eventos, Clock relogio) {
        this.repositorio = repositorio;
        this.cifra = new CifraEnvelope(config.chaveMestra());
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Publicado quando o certificado de uma empresa muda (o cliente da Sefaz em cache deve ser refeito). */
    public record CertificadoTrocado(Long empresaId) {
    }

    /**
     * Guarda o certificado como o ativo da empresa (o anterior fica inativo, para histórico).
     *
     * @throws DfeException senha errada, arquivo que não é um A1, certificado sem CNPJ, de outra empresa ou vencido
     */
    @Transactional
    public CertificadoGuardado guardar(Empresa empresa, byte[] pfx, char[] senha) {
        CertificadoA1 cert = CertificadoA1.carregar(pfx, senha);
        AssinadorXml.conferirCnpj(cert, empresa.getCnpj(), "a empresa");
        if (cert.vencido(relogio)) {
            throw new DfeException("O certificado venceu em " + cert.validoAte().atOffset(ZoneOffset.UTC).toLocalDate()
                    + ": a Sefaz recusaria a conexão.");
        }

        repositorio.findByEmpresaIdAndAtivoTrue(empresa.getId()).ifPresent(antigo -> {
            antigo.setAtivo(false);
            repositorio.saveAndFlush(antigo);
        });

        String contexto = contexto(empresa.getId());
        byte[] chave = cifra.novaChaveDeDados(contexto);
        CertificadoGuardado g = new CertificadoGuardado(empresa.getId(), cert.nomeTitular(), cert.cnpj().orElseThrow(),
                cert.certificado().getIssuerX500Principal().getName(),
                cert.validoDesde().atOffset(ZoneOffset.UTC), cert.validoAte().atOffset(ZoneOffset.UTC), chave,
                RegistroAuditoriaUsuario.atual());
        g.setPfxCifrado(cifra.cifrar(chave, contexto, pfx, "pfx"));
        byte[] senhaBytes = bytes(senha);
        try {
            g.setSenhaCifrada(cifra.cifrar(chave, contexto, senhaBytes, "senha"));
        } finally {
            Arrays.fill(senhaBytes, (byte) 0);
        }
        CertificadoGuardado salvo = repositorio.save(g);
        auditoria.registrar(empresa.getId(), "CERTIFICADO_GUARDADO", "Titular: " + salvo.getTitular()
                + ", válido até " + salvo.getValidoAte().toLocalDate());
        eventos.publishEvent(new CertificadoTrocado(empresa.getId()));
        return salvo;
    }

    @Transactional(readOnly = true)
    public Optional<CertificadoGuardado> ativo(Long empresaId) {
        return repositorio.findByEmpresaIdAndAtivoTrue(empresaId);
    }

    /**
     * Abre o certificado ativo da empresa (decifra em memória).
     *
     * @throws DfeException se a empresa não tem certificado
     */
    @Transactional(readOnly = true)
    public CertificadoA1 abrir(Long empresaId) {
        CertificadoGuardado g = repositorio.findByEmpresaIdAndAtivoTrue(empresaId)
                .orElseThrow(() -> new DfeException("A empresa não tem certificado digital cadastrado."));
        String contexto = contexto(empresaId);
        byte[] senhaBytes = cifra.decifrar(g.getChaveCifrada(), contexto, g.getSenhaCifrada(), "senha");
        char[] senha = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(senhaBytes)).array();
        try {
            return CertificadoA1.carregar(cifra.decifrar(g.getChaveCifrada(), contexto, g.getPfxCifrado(), "pfx"),
                    senha);
        } finally {
            Arrays.fill(senhaBytes, (byte) 0);
            Arrays.fill(senha, '\0');
        }
    }

    static String contexto(Long empresaId) {
        return "empresa:" + empresaId;
    }

    private static byte[] bytes(char[] senha) {
        ByteBuffer b = StandardCharsets.UTF_8.encode(CharBuffer.wrap(senha));
        byte[] r = new byte[b.remaining()];
        b.get(r);
        return r;
    }

    /** Usuário logado, para o campo "criado por". */
    private static final class RegistroAuditoriaUsuario {
        static Long atual() {
            var a = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            return a != null && a.getPrincipal() instanceof br.com.sistemanfe.app.seguranca.UsuarioLogado u
                    ? u.id() : null;
        }
    }
}
