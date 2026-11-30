package br.com.sistemanfe.danfe;

import br.com.sistemanfe.dfe.comum.Ambiente;

/** Acesso à nota de exemplo para os testes de outros pacotes. */
public final class NotaExemploPublica {

    private NotaExemploPublica() {
    }

    public static String nfeProc(Ambiente ambiente) {
        return NotaExemplo.nfeProc(1, ambiente);
    }
}
