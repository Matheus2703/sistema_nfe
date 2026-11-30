package br.com.sistemanfe.dfe.servico;

import br.com.sistemanfe.dfe.DfeException;
import br.com.sistemanfe.dfe.evento.EventoNFe;
import br.com.sistemanfe.dfe.evento.EventoProcessado;
import br.com.sistemanfe.dfe.evento.RetornoEvento;
import br.com.sistemanfe.dfe.evento.TipoEvento;
import br.com.sistemanfe.dfe.servico.ResultadoEvento.Situacao;
import br.com.sistemanfe.dfe.ws.CatalogoWebServices;
import br.com.sistemanfe.dfe.ws.ClienteSefaz;
import br.com.sistemanfe.dfe.ws.SefazComunicacaoException;

import java.time.Duration;
import java.util.Objects;

/**
 * Fluxo completo de registro de um evento já assinado: envia e, se não houver resposta conclusiva, descobre o
 * resultado pela consulta protocolo da nota (que devolve os eventos registrados), sem gerar evento novo.
 *
 * <ul>
 *   <li>Lote processado (128): o {@code retEvento} decide (registrado ou rejeitado).</li>
 *   <li>Duplicidade (573): o evento já estava registrado; o {@code procEventoNFe} vem da consulta. Se o registrado
 *       tiver outro conteúdo (ex.: outra CC-e com a mesma sequência), o resultado é
 *       {@link Situacao#OUTRO_REGISTRADO}.</li>
 *   <li>Timeout depois do envio: consulta a nota, algumas vezes, com espera.</li>
 *   <li>Falha antes do envio: a exceção sobe, nada chegou à Sefaz.</li>
 * </ul>
 *
 * <p>Guardar o evento assinado <em>antes</em> de chamar {@link #registrar}: em {@link Situacao#PENDENTE} ou
 * {@link Situacao#NAO_ENCONTRADO}, é esse mesmo XML que se consulta ou reenvia.
 */
public final class RegistroEvento {

    private final RecepcaoEvento recepcao;
    private final ConsultaProtocolo consulta;
    private final int consultas;
    private final Duration espera;

    public RegistroEvento(ClienteSefaz cliente, CatalogoWebServices catalogo) {
        this(cliente, catalogo, EmissaoNFe.CONSULTAS_PADRAO, EmissaoNFe.ESPERA_PADRAO);
    }

    public RegistroEvento(ClienteSefaz cliente, CatalogoWebServices catalogo, int consultas, Duration espera) {
        if (consultas < 1) {
            throw new IllegalArgumentException("consultas deve ser pelo menos 1");
        }
        this.recepcao = new RecepcaoEvento(cliente, catalogo);
        this.consulta = new ConsultaProtocolo(cliente, catalogo);
        this.consultas = consultas;
        this.espera = Objects.requireNonNull(espera, "espera");
    }

    /**
     * @throws SefazComunicacaoException se a mensagem certamente não chegou à Sefaz (pode tentar de novo)
     */
    public ResultadoEvento registrar(String idLote, EventoNFe evento) {
        RetornoRecepcaoEvento r;
        try {
            r = recepcao.enviar(idLote, evento);
        } catch (SefazComunicacaoException e) {
            if (!e.talvezProcessada()) {
                throw e;
            }
            return recuperar(evento, "Sem resposta da recepção de evento: " + e.getMessage(), true);
        }
        if (!r.loteProcessado()) {
            return new ResultadoEvento(Situacao.LOTE_RECUSADO, r.cStat(), r.xMotivo(), null);
        }
        RetornoEvento re = r.retEvento();
        if (re.registrado()) {
            return new ResultadoEvento(Situacao.REGISTRADO, re.cStat(), re.xMotivo(),
                    EventoProcessado.montar(evento, re));
        }
        if (re.duplicidade()) {
            return recuperar(evento, re.cStat() + " - " + re.xMotivo(), false);
        }
        return new ResultadoEvento(Situacao.REJEITADO, re.cStat(), re.xMotivo(), null);
    }

    /** Procura o evento entre os registrados para a nota (consulta protocolo). */
    public ResultadoEvento consultar(EventoNFe evento) {
        RetornoConsultaProtocolo c = consulta.consultar(evento.chave(), evento.ambiente());
        for (String proc : c.procEventos()) {
            EventoProcessado p;
            try {
                p = EventoProcessado.ler(proc);
            } catch (DfeException e) {
                continue; // evento de outro tipo (ex.: manifestação do destinatário)
            }
            if (!p.evento().id().equals(evento.id()) || !p.retorno().registrado()) {
                continue;
            }
            if (p.evento().conteudo().equals(evento.conteudo())) {
                return new ResultadoEvento(Situacao.REGISTRADO, p.retorno().cStat(), p.retorno().xMotivo(), p);
            }
            return new ResultadoEvento(Situacao.OUTRO_REGISTRADO, p.retorno().cStat(),
                    "Já existe um evento " + evento.tipo().codigo() + " com a sequência " + evento.sequencia()
                            + " registrado para a nota, com outro conteúdo (protocolo " + p.retorno().nProt() + ").",
                    p);
        }
        if (evento.tipo() == TipoEvento.CANCELAMENTO && c.cancelada()) {
            return new ResultadoEvento(Situacao.REGISTRADO, c.cStat(), c.xMotivo()
                    + " (a consulta não devolveu o evento de cancelamento)", null);
        }
        return new ResultadoEvento(Situacao.NAO_ENCONTRADO, c.cStat(),
                "A consulta da nota (" + c.cStat() + " - " + c.xMotivo() + ") não mostra o evento " + evento.id()
                        + ".", null);
    }

    /**
     * @param envioIncerto {@code true} se o envio ficou sem resposta: aí "não encontrado" quer dizer que nada foi
     *                     registrado. Depois de um 573, o evento existe e só falta a consulta mostrá-lo.
     */
    private ResultadoEvento recuperar(EventoNFe evento, String motivo, boolean envioIncerto) {
        String ultimo = motivo;
        String ultimoCStat = null;
        for (int i = 0; i < consultas; i++) {
            pausar();
            try {
                ResultadoEvento r = consultar(evento);
                if (r.situacao() != Situacao.NAO_ENCONTRADO || envioIncerto) {
                    return r;
                }
                ultimoCStat = r.cStat();
                ultimo = r.xMotivo();
            } catch (SefazComunicacaoException e) {
                ultimo = "Consulta sem resposta: " + e.getMessage();
            }
        }
        return new ResultadoEvento(Situacao.PENDENTE, ultimoCStat, motivo + " | " + ultimo
                + " | Consulte a nota " + evento.chave() + " mais tarde.", null);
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
