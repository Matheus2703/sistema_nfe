package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.FormaEmissao;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.evento.EventoNFe;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.servico.ResultadoEvento.Situacao;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.teste.SefazFalsaHttp;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.ServicoSefaz;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Registro de cancelamento e CC-e contra uma Sefaz falsa: registro, rejeição, duplicidade (573) e timeout. */
class RegistroEventoTest {

    private static final char[] SENHA = "teste".toCharArray();
    private static final Duration TIMEOUT = Duration.ofMillis(400);
    private static final ChaveAcesso CHAVE = ChaveAcesso.gerar(UF.RS, YearMonth.of(2026, 11),
            NotasDeTeste.CNPJ_EMITENTE, ModeloDocumento.NFE, 1, 42, FormaEmissao.NORMAL);
    private static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 11, 30, 14, 59, 0, 0, ZoneOffset.ofHours(-3));
    private static final String REGISTRADO = "Evento registrado e vinculado a NF-e";

    private static CertificadoA1 certificado;
    private static EventoNFe cancelamento;
    private static EventoNFe cce;

    @BeforeAll
    static void assinarEventos() {
        certificado = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30).comoPfx(SENHA), SENHA);
        cancelamento = EventoNFe.cancelamento(CHAVE, Ambiente.HOMOLOGACAO, RespostasSefaz.NPROT,
                "Nota emitida em homologacao para teste do sistema", AGORA, certificado);
        cce = cce("Corrigir a descricao do item 1 para CAMISETA DE ALGODAO");
    }

    private static EventoNFe cce(String texto) {
        return EventoNFe.cartaCorrecao(CHAVE, Ambiente.HOMOLOGACAO, 1, texto, AGORA, certificado);
    }

    private static Function<String, String> sefaz(String recepcao, String consulta) {
        return corpo -> corpo.contains("<envEvento") ? recepcao : consulta;
    }

    private static ResultadoEvento registrar(SefazFalsaHttp sefaz, EventoNFe evento) {
        ClienteSefaz cliente = ClienteSefaz.para(certificado).proxy(null).timeoutResposta(TIMEOUT).construir();
        return new RegistroEvento(cliente, CatalogoWebServices.fixo(sefaz.endereco()), 2, Duration.ZERO)
                .registrar("1", evento);
    }

    private static String retEvento(EventoNFe e, String cStat, String xMotivo) {
        return RespostasSefaz.retEvento(CHAVE.valor(), e.tipo().codigo(), e.sequencia(), cStat, xMotivo);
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
    void cancelamentoRegistradoGeraOProcEvento() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(RespostasSefaz.recepcaoEvento(CHAVE.valor(),
                "110111", 1, "135", REGISTRADO), null))) {
            ResultadoEvento r = registrar(sefaz, cancelamento);

            assertThat(r.situacao()).isEqualTo(Situacao.REGISTRADO);
            assertThat(r.cStat()).isEqualTo("135");
            assertThat(r.processado().retorno().nProt()).isEqualTo(RespostasSefaz.NPROT_EVENTO);
            assertThat(r.processado().xml()).startsWith("<procEventoNFe").contains(cancelamento.xml());
            assertThat(sefaz.recebidos()).singleElement().satisfies(req -> {
                assertThat(req.contentType()).contains("action=\"" + ServicoSefaz.RECEPCAO_EVENTO.soapAction() + "\"");
                assertThat(req.corpo()).contains("<nfeDadosMsg xmlns=\"http://www.portalfiscal.inf.br/nfe/wsdl/"
                        + "NFeRecepcaoEvento4\"><envEvento xmlns=\"http://www.portalfiscal.inf.br/nfe\" "
                        + "versao=\"1.00\"><idLote>1</idLote><evento ");
            });
        }
    }

    @Test
    void eventoRejeitadoNaoTemProcEvento() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(RespostasSefaz.recepcaoEvento(CHAVE.valor(),
                "110111", 1, "501", "Rejeicao: Prazo de Cancelamento superior ao previsto na Legislacao"), null))) {
            ResultadoEvento r = registrar(sefaz, cancelamento);

            assertThat(r.situacao()).isEqualTo(Situacao.REJEITADO);
            assertThat(r.cStat()).isEqualTo("501");
            assertThat(r.processado()).isNull();
        }
    }

    @Test
    void loteDeEventoRecusado() {
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(RespostasSefaz.loteEventoRecusado("215",
                "Rejeicao: Falha no schema XML"), null))) {
            ResultadoEvento r = registrar(sefaz, cce);

            assertThat(r.situacao()).isEqualTo(Situacao.LOTE_RECUSADO);
            assertThat(r.cStat()).isEqualTo("215");
        }
    }

    @Test
    void duplicidadeBuscaOEventoRegistradoNaConsulta() {
        String proc = RespostasSefaz.procEvento(cce.xml(), retEvento(cce, "135", REGISTRADO));
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                RespostasSefaz.recepcaoEvento(CHAVE.valor(), "110110", 1, "573", "Rejeicao: Duplicidade de evento"),
                RespostasSefaz.consultaComEventos(CHAVE.valor(), "100", "Autorizado o uso da NF-e", proc)))) {
            ResultadoEvento r = registrar(sefaz, cce);

            assertThat(r.situacao()).isEqualTo(Situacao.REGISTRADO);
            // A cópia que a consulta devolve é o mesmo evento, mas não necessariamente com os mesmos bytes.
            assertThat(r.processado().evento().id()).isEqualTo(cce.id());
            assertThat(r.processado().evento().conteudo()).isEqualTo(cce.conteudo());
            assertThat(r.processado().retorno().cStat()).isEqualTo("135");
        }
    }

    @Test
    void duplicidadeComOutroConteudoAvisaQueOutroEventoEstaRegistrado() {
        EventoNFe anterior = cce("Corrigir o endereco do destinatario para RUA NOVA, 10");
        String proc = RespostasSefaz.procEvento(anterior.xml(), retEvento(anterior, "135", REGISTRADO));
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(sefaz(
                RespostasSefaz.recepcaoEvento(CHAVE.valor(), "110110", 1, "573", "Rejeicao: Duplicidade de evento"),
                RespostasSefaz.consultaComEventos(CHAVE.valor(), "100", "Autorizado o uso da NF-e", proc)))) {
            ResultadoEvento r = registrar(sefaz, cce);

            assertThat(r.situacao()).isEqualTo(Situacao.OUTRO_REGISTRADO);
            assertThat(r.processado().evento().conteudo()).contains("RUA NOVA");
            assertThat(r.xMotivo()).contains("outro conteúdo");
        }
    }

    @Test
    void timeoutSemEventoNaConsultaPermiteReenviar() {
        String consulta = RespostasSefaz.consultaComEventos(CHAVE.valor(), "100", "Autorizado o uso da NF-e");
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(corpo -> corpo.contains("<envEvento")
                ? demorar(RespostasSefaz.loteEventoRecusado("999", "nunca chega")) : consulta)) {
            ResultadoEvento r = registrar(sefaz, cancelamento);

            assertThat(r.situacao()).isEqualTo(Situacao.NAO_ENCONTRADO);
            assertThat(r.processado()).isNull();
        }
    }

    @Test
    void timeoutComEventoNaConsultaRecuperaOProcEvento() {
        String proc = RespostasSefaz.procEvento(cancelamento.xml(), retEvento(cancelamento, "135", REGISTRADO));
        String consulta = RespostasSefaz.consultaComEventos(CHAVE.valor(), "101",
                "Cancelamento de NF-e homologado", proc);
        try (SefazFalsaHttp sefaz = new SefazFalsaHttp(corpo -> corpo.contains("<envEvento")
                ? demorar(RespostasSefaz.loteEventoRecusado("999", "nunca chega")) : consulta)) {
            ResultadoEvento r = registrar(sefaz, cancelamento);

            assertThat(r.situacao()).isEqualTo(Situacao.REGISTRADO);
            assertThat(r.processado().retorno().nProt()).isEqualTo(RespostasSefaz.NPROT_EVENTO);
        }
    }

    @Test
    void loteDeEventoValidaNoSchemaDoTipo() {
        assertThat(RecepcaoEvento.montarLote("123", cancelamento)).startsWith("<envEvento");
        assertThat(RecepcaoEvento.montarLote("123", cce)).contains("<tpEvento>110110</tpEvento>");
        assertThatThrownBy(() -> RecepcaoEvento.montarLote("abc", cce)).hasMessageContaining("idLote");
    }

    @Test
    void enderecoDosEventosNaHomologacaoDoRs() {
        assertThat(CatalogoWebServices.padrao().endereco(UF.RS, ModeloDocumento.NFE, Ambiente.HOMOLOGACAO,
                ServicoSefaz.RECEPCAO_EVENTO))
                .hasToString("https://nfe-homologacao.sefazrs.rs.gov.br/ws/recepcaoevento/recepcaoevento4.asmx");
    }
}
