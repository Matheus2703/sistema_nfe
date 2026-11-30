package br.com.sistemanfe.app.sefaz;

import br.com.sistemanfe.app.ConfiguracaoNFe;
import br.com.sistemanfe.app.certificado.CofreCertificados;
import br.com.sistemanfe.app.certificado.CofreCertificados.CertificadoTrocado;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ContextoTls;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Um {@link ClienteSefaz} por empresa (o TLS mútuo usa o certificado dela), guardado em cache e refeito quando o
 * certificado muda.
 */
@Component
public class ClientesSefaz {

    private static final Logger LOG = LoggerFactory.getLogger(ClientesSefaz.class);

    private final CofreCertificados cofre;
    private final ConfiguracaoNFe config;
    private final Map<Long, ClienteSefaz> cache = new ConcurrentHashMap<>();
    private volatile KeyStore truststore;
    private volatile boolean truststoreLida;

    public ClientesSefaz(CofreCertificados cofre, ConfiguracaoNFe config) {
        this.cofre = cofre;
        this.config = config;
    }

    public ClienteSefaz para(Long empresaId) {
        return cache.computeIfAbsent(empresaId, id -> {
            ClienteSefaz.Construtor c = ClienteSefaz.para(cofre.abrir(id));
            KeyStore ts = truststore();
            if (ts != null) {
                c.confiancaExtra(ts);
            }
            return c.construir();
        });
    }

    @EventListener
    void certificadoTrocado(CertificadoTrocado evento) {
        cache.remove(evento.empresaId());
    }

    private KeyStore truststore() {
        if (!truststoreLida) {
            synchronized (this) {
                if (!truststoreLida) {
                    ConfiguracaoNFe.Truststore t = config.truststore();
                    if (t != null && t.caminho() != null && !t.caminho().isBlank()
                            && Files.isRegularFile(Path.of(t.caminho()))) {
                        truststore = ContextoTls.lerTruststore(Path.of(t.caminho()),
                                (t.senha() == null ? "changeit" : t.senha()).toCharArray());
                        LOG.info("Truststore ICP-Brasil: {}", Path.of(t.caminho()).toAbsolutePath());
                    } else {
                        LOG.warn("Truststore ICP-Brasil não encontrada (NFE_TRUSTSTORE); usando só a confiança "
                                + "padrão do Java, que não reconhece a Sefaz.");
                    }
                    truststoreLida = true;
                }
            }
        }
        return truststore;
    }
}
