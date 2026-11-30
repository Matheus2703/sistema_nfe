package br.com.sistemanfe.app.auditoria;

import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Grava a auditoria com o usuário logado. */
@Service
public class RegistroAuditoria {

    private final AuditoriaRepository repositorio;

    public RegistroAuditoria(AuditoriaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Long empresaId, String acao, String detalhe) {
        repositorio.save(new Auditoria(empresaId, usuarioLogadoId(), acao, detalhe));
    }

    static Long usuarioLogadoId() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof UsuarioLogado u ? u.id() : null;
    }
}
