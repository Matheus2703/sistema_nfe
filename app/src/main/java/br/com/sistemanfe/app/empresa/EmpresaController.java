package br.com.sistemanfe.app.empresa;

import br.com.sistemanfe.app.Documentos;
import br.com.sistemanfe.app.auditoria.RegistroAuditoria;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import br.com.sistemanfe.dfe.comum.UF;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Arrays;
import java.util.List;

/** Lista e escolha de empresa (todos); cadastro e edição (só administrador, conferido na segurança). */
@Controller
public class EmpresaController {

    private final EmpresaRepository empresas;
    private final ContextoEmpresa contexto;
    private final RegistroAuditoria auditoria;

    public EmpresaController(EmpresaRepository empresas, ContextoEmpresa contexto, RegistroAuditoria auditoria) {
        this.empresas = empresas;
        this.contexto = contexto;
        this.auditoria = auditoria;
    }

    @ModelAttribute("ufs")
    List<String> ufs() {
        return Arrays.stream(UF.values()).map(Enum::name).sorted().toList();
    }

    @GetMapping("/empresas")
    String lista(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        model.addAttribute("lista", contexto.acessiveis(logado));
        return "empresas/lista";
    }

    @PostMapping("/empresas/{id}/selecionar")
    String selecionar(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao, @PathVariable Long id) {
        contexto.selecionar(logado, sessao, id);
        return "redirect:/";
    }

    @GetMapping("/empresas/nova")
    String nova(Model model) {
        model.addAttribute("form", new EmpresaForm());
        model.addAttribute("nova", true);
        return "empresas/form";
    }

    @PostMapping("/empresas")
    @Transactional
    public String criar(@Valid @ModelAttribute("form") EmpresaForm form, BindingResult erros, Model model,
                        RedirectAttributes redirect) {
        validarCnpj(form, erros, null);
        if (erros.hasErrors()) {
            model.addAttribute("nova", true);
            return "empresas/form";
        }
        Empresa e = new Empresa();
        form.copiarPara(e);
        empresas.save(e);
        auditoria.registrar(e.getId(), "EMPRESA_CRIADA", e.getCnpj() + " " + e.getRazaoSocial());
        redirect.addFlashAttribute("mensagem", "Empresa " + e.getRazaoSocial() + " cadastrada.");
        return "redirect:/empresas";
    }

    @GetMapping("/empresas/{id}/editar")
    String editar(@PathVariable Long id, Model model) {
        Empresa e = empresas.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("form", EmpresaForm.de(e));
        model.addAttribute("empresaId", id);
        model.addAttribute("nova", false);
        return "empresas/form";
    }

    @PostMapping("/empresas/{id}")
    @Transactional
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute("form") EmpresaForm form, BindingResult erros,
                         Model model, RedirectAttributes redirect) {
        Empresa e = empresas.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        validarCnpj(form, erros, id);
        if (erros.hasErrors()) {
            model.addAttribute("empresaId", id);
            model.addAttribute("nova", false);
            return "empresas/form";
        }
        form.copiarPara(e);
        auditoria.registrar(e.getId(), "EMPRESA_ALTERADA", e.getCnpj() + " " + e.getRazaoSocial());
        redirect.addFlashAttribute("mensagem", "Empresa " + e.getRazaoSocial() + " alterada.");
        return "redirect:/empresas";
    }

    private void validarCnpj(EmpresaForm form, BindingResult erros, Long id) {
        String cnpj = Documentos.normalizar(form.getCnpj());
        if (cnpj == null || cnpj.isEmpty() || erros.hasFieldErrors("cnpj")) {
            return;
        }
        if (!Documentos.cnpjValido(cnpj)) {
            erros.rejectValue("cnpj", "cnpj.invalido", "CNPJ inválido (confira os dígitos).");
        } else if (id == null ? empresas.existsByCnpj(cnpj) : empresas.existsByCnpjAndIdNot(cnpj, id)) {
            erros.rejectValue("cnpj", "cnpj.duplicado", "Já existe uma empresa com este CNPJ.");
        }
    }
}
