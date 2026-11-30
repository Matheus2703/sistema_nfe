package br.com.sistemanfe.app.empresa;

import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import br.com.sistemanfe.app.usuario.Usuario;
import br.com.sistemanfe.app.usuario.UsuarioRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Empresa em que o usuário está trabalhando (guardada na sessão). É o ponto único do isolamento entre empresas:
 * toda tela que mostra ou altera dados de uma empresa pega a empresa por aqui, e o acesso do usuário é conferido
 * no banco a cada requisição (um vínculo removido vale na hora).
 */
@Service
public class ContextoEmpresa {

    static final String ATRIBUTO_SESSAO = "empresaAtualId";

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;

    public ContextoEmpresa(UsuarioRepository usuarios, EmpresaRepository empresas) {
        this.usuarios = usuarios;
        this.empresas = empresas;
    }

    /** Empresas que o usuário pode acessar, em ordem de nome. */
    @Transactional(readOnly = true)
    public List<Empresa> acessiveis(UsuarioLogado logado) {
        Usuario u = usuario(logado);
        if (u.isAdministrador()) {
            return empresas.findAllByOrderByRazaoSocialAsc();
        }
        return u.getEmpresas().stream().sorted(Comparator.comparing(Empresa::getRazaoSocial)).toList();
    }

    /**
     * Empresa atual. Se nenhuma foi escolhida e o usuário acessa uma só, ela é escolhida sozinha.
     *
     * @return vazio se o usuário ainda precisa escolher (ou não tem empresa nenhuma)
     */
    @Transactional(readOnly = true)
    public Optional<Empresa> atual(UsuarioLogado logado, HttpSession sessao) {
        Object id = sessao.getAttribute(ATRIBUTO_SESSAO);
        Usuario u = usuario(logado);
        if (id instanceof Long empresaId) {
            if (u.acessa(empresaId)) {
                return empresas.findById(empresaId).filter(Empresa::isAtiva);
            }
            sessao.removeAttribute(ATRIBUTO_SESSAO);
        }
        List<Empresa> lista = acessiveis(logado).stream().filter(Empresa::isAtiva).toList();
        if (lista.size() == 1) {
            sessao.setAttribute(ATRIBUTO_SESSAO, lista.get(0).getId());
            return Optional.of(lista.get(0));
        }
        return Optional.empty();
    }

    /** Empresa atual, ou erro 409 pedindo para escolher uma (telas que só fazem sentido com empresa). */
    public Empresa exigir(UsuarioLogado logado, HttpSession sessao) {
        return atual(logado, sessao).orElseThrow(() -> new SemEmpresaException());
    }

    /**
     * Troca a empresa atual.
     *
     * @throws ResponseStatusException 404 se a empresa não existe ou o usuário não a acessa (não revela qual)
     */
    @Transactional(readOnly = true)
    public Empresa selecionar(UsuarioLogado logado, HttpSession sessao, Long empresaId) {
        Usuario u = usuario(logado);
        Empresa e = empresas.findById(empresaId).filter(x -> u.acessa(x.getId()) && x.isAtiva())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        sessao.setAttribute(ATRIBUTO_SESSAO, e.getId());
        return e;
    }

    private Usuario usuario(UsuarioLogado logado) {
        return usuarios.findWithEmpresasById(logado.id()).filter(Usuario::isAtivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    /** Nenhuma empresa escolhida: as telas mandam para a escolha de empresa. */
    public static class SemEmpresaException extends RuntimeException {
        public SemEmpresaException() {
            super("Escolha uma empresa.");
        }
    }
}
