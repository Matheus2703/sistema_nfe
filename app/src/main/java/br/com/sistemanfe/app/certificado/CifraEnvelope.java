package br.com.sistemanfe.app.certificado;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Criptografia em envelope com AES-256-GCM.
 *
 * <p>Cada segredo é cifrado com uma chave de dados nova; a chave de dados é cifrada com a chave mestra, que fica fora
 * do banco (variável de ambiente). Quem tiver só o banco não lê nada. O GCM autentica o conteúdo e um "contexto"
 * ({@code AAD}, ex.: "empresa 7, pfx"): um segredo copiado para outra empresa ou outro campo não decifra.
 *
 * <p>Formato de cada valor cifrado: {@code IV (12 bytes) + texto cifrado com a etiqueta GCM (16 bytes)}.
 */
public final class CifraEnvelope {

    static final int TAMANHO_CHAVE = 32;
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_ETIQUETA_BITS = 128;
    private static final String ALGORITMO = "AES/GCM/NoPadding";

    private final SecretKey chaveMestra;
    private final SecureRandom aleatorio = new SecureRandom();

    /**
     * @param chaveMestraBase64 32 bytes em Base64
     * @throws IllegalStateException se a chave faltar ou não tiver 32 bytes
     */
    public CifraEnvelope(String chaveMestraBase64) {
        if (chaveMestraBase64 == null || chaveMestraBase64.isBlank()) {
            throw new IllegalStateException("Defina a chave mestra do cofre em NFE_CHAVE_MESTRA (32 bytes em Base64)."
                    + " Ela cifra os certificados no banco; guarde-a fora do banco.");
        }
        byte[] chave;
        try {
            chave = Base64.getDecoder().decode(chaveMestraBase64.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("NFE_CHAVE_MESTRA não é Base64 válido.");
        }
        if (chave.length != TAMANHO_CHAVE) {
            throw new IllegalStateException("NFE_CHAVE_MESTRA deve ter 32 bytes (256 bits); tem " + chave.length + ".");
        }
        this.chaveMestra = new SecretKeySpec(chave, "AES");
    }

    /** Chave de dados nova, já cifrada pela chave mestra (é ela que vai para o banco). */
    public byte[] novaChaveDeDados(String contexto) {
        byte[] chave = new byte[TAMANHO_CHAVE];
        aleatorio.nextBytes(chave);
        return cifrar(chaveMestra, chave, "chave:" + contexto);
    }

    public byte[] cifrar(byte[] chaveDeDadosCifrada, String contexto, byte[] dados, String campo) {
        return cifrar(abrirChave(chaveDeDadosCifrada, contexto), dados, campo + ":" + contexto);
    }

    public byte[] decifrar(byte[] chaveDeDadosCifrada, String contexto, byte[] cifrado, String campo) {
        return decifrar(abrirChave(chaveDeDadosCifrada, contexto), cifrado, campo + ":" + contexto);
    }

    private SecretKey abrirChave(byte[] chaveDeDadosCifrada, String contexto) {
        return new SecretKeySpec(decifrar(chaveMestra, chaveDeDadosCifrada, "chave:" + contexto), "AES");
    }

    private byte[] cifrar(SecretKey chave, byte[] dados, String aad) {
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher c = Cipher.getInstance(ALGORITMO);
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, iv));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] cifrado = c.doFinal(dados);
            return ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Erro ao cifrar: " + e.getMessage(), e);
        }
    }

    private byte[] decifrar(SecretKey chave, byte[] valor, String aad) {
        try {
            Cipher c = Cipher.getInstance(ALGORITMO);
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, valor, 0, TAMANHO_IV));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            return c.doFinal(valor, TAMANHO_IV, valor.length - TAMANHO_IV);
        } catch (GeneralSecurityException e) {
            throw new CofreException("Não foi possível decifrar o certificado guardado (chave mestra diferente da "
                    + "usada para guardá-lo, ou dado alterado no banco).", e);
        }
    }

    /** Falha ao abrir um segredo guardado. */
    public static class CofreException extends RuntimeException {
        public CofreException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}
