package br.com.sistemanfe.app.usuario;

import br.com.sistemanfe.app.auditoria.RegistroAuditoria;
import br.com.sistemanfe.app.empresa.EmpresaRepository;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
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

/** Cadastro de usuários e das empresas que cada um acessa (só administrador, conferido na segurança). */
@Controller
public class UsuarioController {

    static final int TAMANHO_MINIMO_SENHA = 10;

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder codificador;
    private final RegistroAuditoria auditoria;

    public UsuarioController(UsuarioRepository usuarios, EmpresaRepository empresas, PasswordEncoder codificador,
                             RegistroAuditoria auditoria) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.codificador = codificador;
        this.auditoria = auditoria;
    }

    @GetMapping("/usuarios")
    String lista(Model model) {
        model.addAttribute("lista", usuarios.findAllByOrderByNomeAsc());
        return "usuarios/lista";
    }

    @GetMapping("/usuarios/novo")
    String novo(Model model) {
        model.addAttribute("form", new UsuarioForm());
        return formulario(model, null);
    }

    @PostMapping("/usuarios")
    @Transactional
    public String criar(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult erros, Model model,
                        RedirectAttributes redirect) {
        if (!erros.hasFieldErrors("login") && usuarios.existsByLogin(form.getLogin())) {
            erros.rejectValue("login", "login.duplicado", "Já existe um usuário com este login.");
        }
        validarSenha(form.getSenha(), true, erros);
        if (erros.hasErrors()) {
            return formulario(model, null);
        }
        Usuario u = new Usuario(form.getLogin(), form.getNome().strip(), codificador.encode(form.getSenha()),
                form.isAdministrador());
        u.setAtivo(form.isAtivo());
        u.getEmpresas().addAll(empresas.findAllById(form.getEmpresaIds()));
        usuarios.save(u);
        auditoria.registrar(null, "USUARIO_CRIADO", u.getLogin());
        redirect.addFlashAttribute("mensagem", "Usuário " + u.getLogin() + " criado.");
        return "redirect:/usuarios";
    }

    @GetMapping("/usuarios/{id}/editar")
    String editar(@PathVariable Long id, Model model) {
        Usuario u = usuarios.findWithEmpresasById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("form", UsuarioForm.de(u));
        return formulario(model, id);
    }

    @PostMapping("/usuarios/{id}")
    @Transactional
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute("form") UsuarioForm form, BindingResult erros,
                         @AuthenticationPrincipal UsuarioLogado logado, Model model, RedirectAttributes redirect) {
        Usuario u = usuarios.findWithEmpresasById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        validarSenha(form.getSenha(), false, erros);
        if (u.getId().equals(logado.id()) && (!form.isAdministrador() || !form.isAtivo())) {
            erros.reject("proprio", "Você não pode tirar o seu próprio acesso de administrador nem se desativar.");
        }
        if (erros.hasErrors()) {
            form.setLogin(u.getLogin());
            return formulario(model, id);
        }
        u.setNome(form.getNome().strip());
        u.setAdministrador(form.isAdministrador());
        u.setAtivo(form.isAtivo());
        u.getEmpresas().clear();
        u.getEmpresas().addAll(empresas.findAllById(form.getEmpresaIds()));
        if (form.getSenha() != null && !form.getSenha().isEmpty()) {
            u.setSenhaHash(codificador.encode(form.getSenha()));
        }
        auditoria.registrar(null, "USUARIO_ALTERADO", u.getLogin());
        redirect.addFlashAttribute("mensagem", "Usuário " + u.getLogin() + " alterado.");
        return "redirect:/usuarios";
    }

    private String formulario(Model model, Long id) {
        model.addAttribute("usuarioId", id);
        model.addAttribute("todasEmpresas", empresas.findAllByOrderByRazaoSocialAsc());
        return "usuarios/form";
    }

    private static void validarSenha(String senha, boolean obrigatoria, BindingResult erros) {
        boolean vazia = senha == null || senha.isEmpty();
        if ((obrigatoria || !vazia) && (vazia || senha.length() < TAMANHO_MINIMO_SENHA)) {
            erros.rejectValue("senha", "senha.curta", "A senha deve ter pelo menos " + TAMANHO_MINIMO_SENHA
                    + " caracteres.");
        }
    }
}
