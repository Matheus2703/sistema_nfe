package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.nfe.MontadorNFe;
import br.com.sistemanfe.dfe.nfe.NFeAssinada;
import br.com.sistemanfe.dfe.servico.ResultadoEmissao.Situacao;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.teste.SefazFalsaHttp;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.SefazComunicacaoException;
import br.com.sistemanfe.dfe.xml.ValidadorXsd;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fluxo de emissão contra uma Sefaz falsa: autorização, duplicidade, 103, timeout e consulta pela chave. */
class EmissaoNFeTest {

    private static final char[] SENHA = "teste".toCharArray();
    private static final Duration TIMEOUT = Duration.ofMillis(400);

    private static CertificadoA1 certificado;
    private static NFeAssinada nfe;

    @BeforeAll
    static void assinarNota() {
        certificado = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30).comoPfx(SENHA), SENHA);
        nfe = NFeAssinada.assinar(MontadorNFe.montar(NotasDeTeste.nfeMinima()), certificado);
    }

    private static String chave() {
        return nfe.chave().valor();
    }

    private static String autorizada() {
        return RespostasSefaz.autorizacao(chave(), nfe.digestValue(), "100", "Autorizado o uso da NF-e");
    }

    private static String consultaAutorizada() {
        return RespostasSefaz.consultaAutorizada(chave(), nfe.digestValue());
    }

    /** Responde a autorização e a consulta com funções diferentes. */
    private static Function<String, String> sefaz(Function<Integer, String> autorizacao,
                                                  Function<Integer, String> consulta) {
        AtomicInteger envios = new AtomicInteger();
        AtomicInteger consultas = new AtomicInteger();
        return corpo -> corpo.contains("<enviNFe")
                ? autorizacao.apply(envios.incrementAndGet())
                : consulta.apply(consultas.incrementAndGet());
    }

    private static ResultadoEmissao emitir(SefazFalsaHttp sefaz) {
        ClienteSefaz cliente = ClienteSefaz.para(certificado).proxy(null).timeoutResposta(TIMEOUT).construir();
        return new EmissaoNFe(cliente, CatalogoWebServices.fixo(sefaz.endereco()), 3, Duration.ZERO)
                .emitir("1", nfe);
    }

    private static long consultasFeitas(SefazFalsaHttp sefaz) {
        return sefaz.recebidos().stream().filter(r -> r.corpo().contains("<consSitNFe")).count();
    }

    private static String demorar(String resposta) {
        try {
            Thread.sleep(TIMEOUT.multipliedBy(3));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return resposta;
    }

    @Test
    void autorizadaDiretoGeraONfeProc() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(n -> autorizada(), n -> consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.AUTORIZADA);
            assertThat(r.cStat()).isEqualTo("100");
            assertThat(r.protocolo().nProt()).isEqualTo(RespostasSefaz.NPROT);
            assertThat(ValidadorXsd.para("procNFe_v4.00.xsd").validar(r.nfeProc())).isEmpty();
            assertThat(consultasFeitas(sefaz)).isZero();
        }
    }

    @Test
    void rejeitadaNaoConsultaNemGeraNfeProc() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> RespostasSefaz.autorizacao(chave(), "209", "Rejeicao: IE do emitente invalida"),
                n -> consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.REJEITADA);
            assertThat(r.cStat()).isEqualTo("209");
            assertThat(r.xMotivo()).contains("IE do emitente");
            assertThat(r.nfeProc()).isNull();
            assertThat(consultasFeitas(sefaz)).isZero();
        }
    }

    @Test
    void loteRecusadoNaoTemProtocolo() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> RespostasSefaz.loteRecusado("225", "Rejeicao: Falha no Schema XML da NFe"),
                n -> consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.LOTE_RECUSADO);
            assertThat(r.cStat()).isEqualTo("225");
            assertThat(r.protocolo()).isNull();
        }
    }

    @Test
    void duplicidadeRecuperaOProtocoloOriginalPelaConsulta() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> RespostasSefaz.autorizacao(chave(), "204", "Rejeicao: Duplicidade de NF-e"),
                n -> consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.AUTORIZADA);
            assertThat(r.nfeProc()).contains("<nProt>" + RespostasSefaz.NPROT);
            assertThat(consultasFeitas(sefaz)).isEqualTo(1);
        }
    }

    @Test
    void loteAssincronoConsultaAteSairOResultado() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> RespostasSefaz.loteRecebido("431000012345678"),
                n -> n < 3 ? RespostasSefaz.consultaNaoConsta(chave()) : consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.AUTORIZADA);
            assertThat(consultasFeitas(sefaz)).isEqualTo(3);
        }
    }

    @Test
    void loteAssincronoSemResultadoFicaPendente() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> RespostasSefaz.loteRecebido("431000012345678"),
                n -> RespostasSefaz.consultaNaoConsta(chave())))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.PENDENTE);
            assertThat(r.xMotivo()).contains(chave());
            assertThat(consultasFeitas(sefaz)).isEqualTo(3);
        }
    }

    @Test
    void timeoutNaAutorizacaoERecuperadoPelaConsulta() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> demorar(autorizada()),
                n -> consultaAutorizada()))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.AUTORIZADA);
            assertThat(r.nfeProc()).isNotNull();
            assertThat(consultasFeitas(sefaz)).isEqualTo(1);
        }
    }

    @Test
    void timeoutEConsultaSemANotaQuerDizerQueNaoChegou() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> demorar(autorizada()),
                n -> RespostasSefaz.consultaNaoConsta(chave())))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.NAO_RECEBIDA);
            assertThat(r.cStat()).isEqualTo("217");
            assertThat(consultasFeitas(sefaz)).isEqualTo(1);
        }
    }

    @Test
    void timeoutTambemNaConsultaFicaPendente() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                n -> demorar(autorizada()),
                n -> demorar(consultaAutorizada())))) {
            ResultadoEmissao r = emitir(sefaz);

            assertThat(r.situacao()).isEqualTo(Situacao.PENDENTE);
            assertThat(r.xMotivo()).contains("Consulta sem resposta");
        }
    }

    @Test
    void semConexaoAExcecaoSobePorqueNadaChegouNaSefaz() throws Exception {
        int portaFechada;
        try (ServerSocket s = new ServerSocket(0)) {
            portaFechada = s.getLocalPort();
        }
        ClienteSefaz cliente = ClienteSefaz.para(certificado).proxy(null).construir();
        EmissaoNFe emissao = new EmissaoNFe(cliente,
                CatalogoWebServices.fixo(URI.create("http://localhost:" + portaFechada + "/ws")), 3, Duration.ZERO);

        assertThatThrownBy(() -> emissao.emitir("1", nfe))
                .isInstanceOfSatisfying(SefazComunicacaoException.class,
                        e -> assertThat(e.talvezProcessada()).isFalse());
    }
}
