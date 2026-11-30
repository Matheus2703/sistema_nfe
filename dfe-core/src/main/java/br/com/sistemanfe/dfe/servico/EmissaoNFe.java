package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.nfe.NFeAssinada;
import br.com.sistemanfe.dfe.nfe.NFeProcessada;
import br.com.sistemanfe.dfe.nfe.ProtocoloNFe;
import br.com.sistemanfe.dfe.servico.ResultadoEmissao.Situacao;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.SefazComunicacaoException;

import java.time.Duration;
import java.util.Objects;

/**
 * Fluxo completo de emissão de uma NF-e já assinada: envia para autorização e, se não houver resposta conclusiva,
 * descobre o resultado pela consulta protocolo, sem nunca gerar nota nova.
 *
 * <ul>
 *   <li>Lote processado (104): o protocolo decide (autorizada, denegada ou rejeitada).</li>
 *   <li>Duplicidade (204): a nota já tinha chegado; o protocolo original vem da consulta.</li>
 *   <li>Lote assíncrono (103) ou timeout depois do envio: consulta pela chave, algumas vezes, com espera.</li>
 *   <li>Falha antes do envio (conexão recusada, TLS): a exceção sobe, nada chegou à Sefaz.</li>
 * </ul>
 *
 * <p>Guardar o XML assinado <em>antes</em> de chamar {@link #emitir}: se o resultado for {@link Situacao#PENDENTE}
 * ou {@link Situacao#NAO_RECEBIDA}, é esse mesmo XML que se consulta ou reenvia.
 */
public final class EmissaoNFe {

    public static final int CONSULTAS_PADRAO = 3;
    public static final Duration ESPERA_PADRAO = Duration.ofSeconds(3);

    private final AutorizacaoNFe autorizacao;
    private final ConsultaProtocolo consulta;
    private final int consultas;
    private final Duration espera;

    public EmissaoNFe(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this(cliente, catalogo, CONSULTAS_PADRAO, ESPERA_PADRAO);
    }

    /**
     * @param consultas quantas vezes consultar a nota quando a autorização não for conclusiva
     * @param espera    pausa antes de cada consulta
     */
    public EmissaoNFe(ClienteSefaz cliente, CatalogoWebServices catalogo, int consultas, Duration espera) {
        if (consultas < 1) {
            throw new IllegalArgumentException("consultas deve ser pelo menos 1");
        }
        this.autorizacao = new AutorizacaoNFe(cliente, catalogo);
        this.consulta = new ConsultaProtocolo(cliente, catalogo);
        this.consultas = consultas;
        this.espera = Objects.requireNonNull(espera, "espera");
    }

    /**
     * @throws SefazComunicacaoException se a mensagem certamente não chegou à Sefaz (pode tentar de novo)
     */
    public ResultadoEmissao emitir(String idLote, NFeAssinada nfe) {
        RetornoAutorizacao r;
        try {
            r = autorizacao.autorizar(idLote, nfe);
        } catch (SefazComunicacaoException e) {
            if (!e.talvezProcessada()) {
                throw e;
            }
            return recuperar(nfe, "Sem resposta da autorização: " + e.getMessage(), true);
        }
        if (r.loteProcessado()) {
            if (r.protocolo().duplicidade()) {
                return recuperar(nfe, r.protocolo().cStat() + " - " + r.protocolo().xMotivo(), false);
            }
            return deProtocolo(nfe, r.protocolo());
        }
        if (r.aguardandoProcessamento()) {
            return recuperar(nfe, "Lote " + r.nRec() + " ainda em processamento (103).", false);
        }
        return new ResultadoEmissao(Situacao.LOTE_RECUSADO, r.cStat(), r.xMotivo(), null, null);
    }

    /** Consulta a nota pela chave e, se ela tiver protocolo, monta o resultado (inclusive o {@code nfeProc}). */
    public ResultadoEmissao consultar(NFeAssinada nfe) {
        RetornoConsultaProtocolo c = consulta.consultar(nfe.chave(), nfe.ambiente());
        if (c.protocolo() != null) {
            return deProtocolo(nfe, c.protocolo());
        }
        Situacao s = c.naoConsta() ? Situacao.NAO_RECEBIDA : Situacao.PENDENTE;
        return new ResultadoEmissao(s, c.cStat(), c.xMotivo(), null, null);
    }

    /**
     * @param envioIncerto {@code true} se a autorização ficou sem resposta: aí 217 quer dizer que nada chegou.
     *                     Depois de um 103, 217 quer dizer apenas que o lote ainda não foi processado.
     */
    private ResultadoEmissao recuperar(NFeAssinada nfe, String motivo, boolean envioIncerto) {
        String ultimo = motivo;
        String ultimoCStat = null;
        for (int i = 0; i < consultas; i++) {
            pausar();
            try {
                ResultadoEmissao r = consultar(nfe);
                if (r.protocolo() != null) {
                    return r;
                }
                ultimoCStat = r.cStat();
                ultimo = r.cStat() + " - " + r.xMotivo();
                if (r.situacao() == Situacao.NAO_RECEBIDA && envioIncerto) {
                    return r;
                }
            } catch (SefazComunicacaoException e) {
                ultimo = "Consulta sem resposta: " + e.getMessage();
            }
        }
        return new ResultadoEmissao(Situacao.PENDENTE, ultimoCStat,
                ultimo + " | Consulte a nota pela chave " + nfe.chave() + " mais tarde.", null, null);
    }

    private static ResultadoEmissao deProtocolo(NFeAssinada nfe, ProtocoloNFe p) {
        if (p.autorizada()) {
            return new ResultadoEmissao(Situacao.AUTORIZADA, p.cStat(), p.xMotivo(), p, NFeProcessada.montar(nfe, p));
        }
        if (p.denegada()) {
            return new ResultadoEmissao(Situacao.DENEGADA, p.cStat(), p.xMotivo(), p, NFeProcessada.montar(nfe, p));
        }
        return new ResultadoEmissao(Situacao.REJEITADA, p.cStat(), p.xMotivo(), p, null);
    }

    private void pausar() {
        if (espera.isZero()) {
            return;
        }
        try {
            Thread.sleep(espera);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SefazComunicacaoException("Consulta interrompida.", true, e);
        }
    }
}
