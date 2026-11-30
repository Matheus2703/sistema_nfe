package br.com.sistemanfe.dfe.evento;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.certificado.CertificadoA1;
import br.com.sistemanfe.dfe.comum.Ambiente;
import br.com.sistemanfe.dfe.comum.FormaEmissao;
import br.com.sistemanfe.dfe.comum.ModeloDocumento;
import br.com.sistemanfe.dfe.comum.UF;
import br.com.sistemanfe.dfe.nfe.ChaveAcesso;
import br.com.sistemanfe.dfe.teste.CertificadosDeTeste;
import br.com.sistemanfe.dfe.teste.ConferenciaAssinatura;
import br.com.sistemanfe.dfe.teste.NotasDeTeste;
import br.com.sistemanfe.dfe.teste.RespostasSefaz;
import br.com.sistemanfe.dfe.xml.Xml;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventoNFeTest {

    private static final char[] SENHA = "teste".toCharArray();
    static final ChaveAcesso CHAVE = ChaveAcesso.gerar(UF.RS, YearMonth.of(2026, 11), NotasDeTeste.CNPJ_EMITENTE,
            ModeloDocumento.NFE, 1, 42, FormaEmissao.NORMAL);
    static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 11, 30, 14, 59, 0, 0, ZoneOffset.ofHours(-3));
    static final String JUSTIFICATIVA = "Nota emitida em homologacao para teste do sistema";

    private static CertificadoA1 certificado;

    @BeforeAll
    static void certificado() {
        certificado = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("EMPRESA FICTICIA DE TESTE LTDA",
                NotasDeTeste.CNPJ_EMITENTE, null, 30).comoPfx(SENHA), SENHA);
    }

    static EventoNFe cancelamento(CertificadoA1 cert) {
        return EventoNFe.cancelamento(CHAVE, Ambiente.HOMOLOGACAO, RespostasSefaz.NPROT, JUSTIFICATIVA, AGORA, cert);
    }

    @Test
    void cancelamentoNoLeiauteDaSefazEAssinado() throws Exception {
        EventoNFe e = cancelamento(certificado);

        assertThat(e.id()).isEqualTo("ID110111" + CHAVE.valor() + "01");
        assertThat(e.tipo()).isEqualTo(TipoEvento.CANCELAMENTO);
        assertThat(e.sequencia()).isEqualTo(1);
        assertThat(e.xml()).startsWith("<evento xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"1.00\">"
                        + "<infEvento Id=\"" + e.id() + "\">")
                .contains("<cOrgao>43</cOrgao><tpAmb>2</tpAmb><CNPJ>" + NotasDeTeste.CNPJ_EMITENTE + "</CNPJ>"
                        + "<chNFe>" + CHAVE.valor() + "</chNFe><dhEvento>2026-11-30T14:59:00-03:00</dhEvento>"
                        + "<tpEvento>110111</tpEvento><nSeqEvento>1</nSeqEvento><verEvento>1.00</verEvento>"
                        + "<detEvento versao=\"1.00\"><descEvento>Cancelamento</descEvento>"
                        + "<nProt>" + RespostasSefaz.NPROT + "</nProt><xJust>" + JUSTIFICATIVA + "</xJust>"
                        + "</detEvento></infEvento><Signature xmlns=\"http://www.w3.org/2000/09/xmldsig#\">")
                .endsWith("</Signature></evento>")
                .doesNotContain("&#13;");
        assertThat(ConferenciaAssinatura.confere(e.xml(), certificado.certificado().getPublicKey())).isTrue();
    }

    @Test
    void cartaDeCorrecaoComSequenciaECondicaoDeUso() throws Exception {
        EventoNFe e = EventoNFe.cartaCorrecao(CHAVE, Ambiente.HOMOLOGACAO, 3,
                "Corrigir a descricao do produto do item 1 para CAMISETA DE ALGODAO", AGORA, certificado);

        assertThat(e.id()).isEqualTo("ID110110" + CHAVE.valor() + "03");
        assertThat(e.xml()).contains("<tpEvento>110110</tpEvento><nSeqEvento>3</nSeqEvento>")
                .contains("<descEvento>Carta de Correcao</descEvento><xCorrecao>Corrigir a descricao")
                .contains("<xCondUso>" + EventoNFe.CONDICAO_USO_CCE + "</xCondUso>");
        assertThat(e.conteudo()).startsWith("Carta de Correcao").contains("CAMISETA DE ALGODAO");
        assertThat(ConferenciaAssinatura.confere(e.xml(), certificado.certificado().getPublicKey())).isTrue();
    }

    @Test
    void quebrasDeLinhaEEspacosSobrandoSaoJuntados() {
        EventoNFe e = EventoNFe.cartaCorrecao(CHAVE, Ambiente.HOMOLOGACAO, 1,
                "  Corrigir o endereco\r\n do destinatario:   RUA NOVA, 10  ", AGORA, certificado);

        assertThat(e.xml()).contains("<xCorrecao>Corrigir o endereco do destinatario: RUA NOVA, 10</xCorrecao>");
    }

    @Test
    void textosForaDoTamanhoOuComCaracteresQueASefazNaoAceita() {
        assertThatThrownBy(() -> EventoNFe.cancelamento(CHAVE, Ambiente.HOMOLOGACAO, RespostasSefaz.NPROT,
                "curta demais", AGORA, certificado))
                .isInstanceOf(DfeException.class).hasMessageContaining("15 a 255");
        assertThatThrownBy(() -> EventoNFe.cartaCorrecao(CHAVE, Ambiente.HOMOLOGACAO, 1,
                "Corrigir o nome – com travessao", AGORA, certificado))
                .isInstanceOf(DfeException.class).hasMessageContaining("'–'");
        assertThatThrownBy(() -> EventoNFe.cartaCorrecao(CHAVE, Ambiente.HOMOLOGACAO, 21,
                "Texto de correcao valido aqui", AGORA, certificado))
                .isInstanceOf(DfeException.class).hasMessageContaining("1 a 20");
        assertThatThrownBy(() -> EventoNFe.cancelamento(CHAVE, Ambiente.HOMOLOGACAO, "123", JUSTIFICATIVA, AGORA,
                certificado))
                .isInstanceOf(DfeException.class).hasMessageContaining("Protocolo");
    }

    @Test
    void certificadoDeOutraEmpresaNaoAssinaOEvento() {
        CertificadoA1 outro = CertificadoA1.carregar(CertificadosDeTeste.eCnpj("OUTRA EMPRESA",
                NotasDeTeste.CNPJ_DESTINATARIO, null, 30).comoPfx(SENHA), SENHA);

        assertThatThrownBy(() -> cancelamento(outro))
                .isInstanceOf(DfeException.class).hasMessageContaining(NotasDeTeste.CNPJ_DESTINATARIO);
    }

    @Test
    void releOEventoGravadoSemMudarOTexto() {
        EventoNFe e = cancelamento(certificado);

        EventoNFe lido = EventoNFe.ler("﻿<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + e.xml());

        assertThat(lido.xml()).isEqualTo(e.xml());
        assertThat(lido.id()).isEqualTo(e.id());
        assertThat(lido.tipo()).isEqualTo(TipoEvento.CANCELAMENTO);
        assertThat(lido.chave()).isEqualTo(CHAVE);
        assertThat(lido.ambiente()).isEqualTo(Ambiente.HOMOLOGACAO);
        assertThatThrownBy(() -> EventoNFe.ler("<NFe xmlns=\"" + Xml.NS_NFE + "\"/>"))
                .isInstanceOf(DfeException.class).hasMessageContaining("<evento>");
    }

    @Test
    void procEventoJuntaEventoERetornoEValidaNoSchema() {
        EventoNFe e = cancelamento(certificado);
        RetornoEvento r = RetornoEvento.ler(Xml.ler(RespostasSefaz.retEvento(CHAVE.valor(), "110111", 1, "135",
                "Evento registrado e vinculado a NF-e")).getDocumentElement());

        EventoProcessado p = EventoProcessado.montar(e, r);

        assertThat(r.registrado()).isTrue();
        assertThat(r.nProt()).isEqualTo(RespostasSefaz.NPROT_EVENTO);
        assertThat(p.xml()).startsWith("<procEventoNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"1.00\">"
                + e.xml() + "<retEvento").endsWith("</retEvento></procEventoNFe>");
        EventoProcessado lido = EventoProcessado.ler(p.xml());
        assertThat(lido.evento().id()).isEqualTo(e.id());
        assertThat(lido.retorno().nProt()).isEqualTo(RespostasSefaz.NPROT_EVENTO);
    }

    @Test
    void procEventoRecusaRetornoDeOutroEventoOuNaoRegistrado() {
        EventoNFe e = cancelamento(certificado);
        RetornoEvento outro = RetornoEvento.ler(Xml.ler(RespostasSefaz.retEvento(CHAVE.valor(), "110110", 1, "135",
                "Evento registrado e vinculado a NF-e")).getDocumentElement());
        RetornoEvento rejeitado = RetornoEvento.ler(Xml.ler(RespostasSefaz.retEvento(CHAVE.valor(), "110111", 1,
                "501", "Rejeicao: Prazo de cancelamento superior ao previsto na Legislacao")).getDocumentElement());

        assertThatThrownBy(() -> EventoProcessado.montar(e, outro)).hasMessageContaining("110110");
        assertThatThrownBy(() -> EventoProcessado.montar(e, rejeitado)).hasMessageContaining("501");
    }
}
