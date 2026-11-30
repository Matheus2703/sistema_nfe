package br.com.sistemanfe.app.web;

import br.com.sistemanfe.app.auditoria.AuditoriaRepository;
import br.com.sistemanfe.app.certificado.CofreCertificados;
import br.com.sistemanfe.app.empresa.ContextoEmpresa;
import br.com.sistemanfe.app.empresa.Empresa;
import br.com.sistemanfe.app.sefaz.ClientesSefaz;
import br.com.sistemanfe.app.seguranca.UsuarioLogado;
import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.servico.ConsultaStatusServico;
import br.com.sistemanfe.dfe.servico.RetornoStatusServico;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import java.time.Clock;

/** Painel da empresa atual: situação do certificado, ambiente, teste de comunicação com a Sefaz e auditoria. */
@Controller
class PainelController {

    private final ContextoEmpresa contexto;
    private final CofreCertificados cofre;
    private final ClientesSefaz clientes;
    private final AuditoriaRepository auditoria;
    private final Clock relogio;

    PainelController(ContextoEmpresa contexto, CofreCertificados cofre, ClientesSefaz clientes,
                     AuditoriaRepository auditoria, Clock relogio) {
        this.contexto = contexto;
        this.cofre = cofre;
        this.clientes = clientes;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @GetMapping("/")
    String painel(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao, Model model) {
        Empresa e = contexto.exigir(logado, sessao);
        cofre.ativo(e.getId()).ifPresent(c -> {
            model.addAttribute("certificado", c);
            model.addAttribute("diasParaVencer", c.diasParaVencer(relogio));
        });
        model.addAttribute("atividades", auditoria.findTop20ByEmpresaIdOrderByEmDesc(e.getId()));
        return "painel";
    }

    /** Consulta o status do serviço da Sefaz com o certificado da empresa (fragmento para o htmx). */
    @PostMapping("/sefaz/status")
    String status(@AuthenticationPrincipal UsuarioLogado logado, HttpSession sessao, Model model) {
        Empresa e = contexto.exigir(logado, sessao);
        try {
            RetornoStatusServico r = new ConsultaStatusServico(clientes.para(e.getId()), CatalogoWebServices.padrao())
                    .consultar(UF.valueOf(e.getUf()), ModeloDocumento.NFE, e.ambienteSefaz());
            model.addAttribute("retorno", r);
        } catch (DfeException ex) {
            model.addAttribute("erro", ex.getMessage());
        }
        return "painel :: status";
    }
}
