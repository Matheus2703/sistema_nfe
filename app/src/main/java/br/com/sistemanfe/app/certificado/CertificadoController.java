package br.com.sistemanfe.app.certificado;

import br.com.sistemanfe.app.empresa.ContextoEmpresa;
import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import br.com.sistemanfe.dfe.DfeException;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.Clock;
import java.util.Arrays;

/** Certificado digital da empresa atual: ver o atual e enviar um novo (.pfx + senha). */
@Controller
class CertificadoController {

    private final ContextoEmpresa contexto;
    private final CofreCertificados cofre;
    private final Clock relogio;

    CertificadoController(ContextoEmpresa contexto, CofreCertificados cofre, Clock relogio) {
        this.contexto = contexto;
        this.cofre = cofre;
        this.relogio = relogio;
    }

    @GetMapping("/certificado")
    String ver(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao, Model model) {
        Empresa e = contexto.exigir(logado, sessao);
        cofre.ativo(e.getId()).ifPresent(c -> {
            model.addAttribute("certificado", c);
            model.addAttribute("diasParaVencer", c.diasParaVencer(relogio));
        });
        return "certificado";
    }

    @PostMapping("/certificado")
    String enviar(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao,
                  @RequestParam("arquivo") MultipartFile arquivo, @RequestParam("senha") String senhaTexto,
                  RedirectAttributes redirect) throws IOException {
        Empresa e = contexto.exigir(logado, sessao);
        char[] senha = senhaTexto.toCharArray();
        try {
            if (arquivo.isEmpty()) {
                redirect.addFlashAttribute("erro", "Escolha o arquivo .pfx do certificado.");
                return "redirect:/certificado";
            }
            CertificadoGuardado c = cofre.guardar(e, arquivo.getBytes(), senha);
            redirect.addFlashAttribute("mensagem", "Certificado de " + c.getTitular() + " guardado (válido até "
                    + c.getValidoAte().toLocalDate() + ").");
        } catch (DfeException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        } finally {
            Arrays.fill(senha, '\0');
        }
        return "redirect:/certificado";
    }
}
