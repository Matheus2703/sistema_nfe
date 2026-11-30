package br.com.sistemanfe.app.web;

import br.com.sistemanfe.app.empresa.ContextoEmpresa;
import br.com.sistemanfe.app.empresa.ContextoEmpresa.SemEmpresaException;
import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** Dados do cabeçalho em todas as telas: usuário, empresa atual e as empresas que ele pode escolher. */
@ControllerAdvice
class ModeloComum {

    private final ContextoEmpresa contexto;

    ModeloComum(ContextoEmpresa contexto) {
        this.contexto = contexto;
    }

    @ModelAttribute
    void cabecalho(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao, Model model) {
        if (logado == null) {
            return;
        }
        model.addAttribute("usuarioLogado", logado);
        Empresa atual = contexto.atual(logado, sessao).orElse(null);
        model.addAttribute("empresaAtual", atual);
        List<Empresa> acessiveis = contexto.acessiveis(logado).stream().filter(Empresa::isAtiva).toList();
        model.addAttribute("empresasDoUsuario", acessiveis);
    }

    @ExceptionHandler(SemEmpresaException.class)
    String semEmpresa(RedirectAttributes redirect) {
        redirect.addFlashAttribute("aviso", "Escolha a empresa em que vai trabalhar.");
        return "redirect:/empresas";
    }
}
