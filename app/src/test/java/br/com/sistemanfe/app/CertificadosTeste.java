package br.com.sistemanfe.app;

import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERTaggedObject;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/** Gera .pfx autoassinados no estilo e-CNPJ, só para os testes. */
public final class CertificadosTeste {

    private CertificadosTeste() {
    }

    /** @param validadeDias negativo gera um certificado já vencido */
    public static byte[] pfx(String nome, String cnpj, char[] senha, int validadeDias) {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            KeyPair kp = kpg.generateKeyPair();
            X500Name dn = new X500Name("CN=" + nome + ":" + cnpj + ", OU=Teste, O=ICP-Brasil, C=BR");
            Instant agora = Instant.now();
            Instant inicio = validadeDias < 0 ? agora.minus(30, ChronoUnit.DAYS) : agora.minus(1, ChronoUnit.DAYS);
            JcaX509v3CertificateBuilder b = new JcaX509v3CertificateBuilder(dn, BigInteger.valueOf(agora.toEpochMilli()),
                    Date.from(inicio), Date.from(agora.plus(validadeDias, ChronoUnit.DAYS)), dn, kp.getPublic());
            b.addExtension(Extension.subjectAlternativeName, false, new GeneralNames(new GeneralName(
                    GeneralName.otherName, new DERSequence(new ASN1Encodable[]{
                    new ASN1ObjectIdentifier("2.16.76.1.3.3"),
                    new DERTaggedObject(true, 0, new DEROctetString(cnpj.getBytes()))}))));
            X509Certificate cert = new JcaX509CertificateConverter().getCertificate(
                    b.build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate())));
            KeyStore ks = KeyStore.getInstance("PKCS12");
            ks.load(null, null);
            ks.setKeyEntry("teste", kp.getPrivate(), senha, new X509Certificate[]{cert});
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ks.store(out, senha);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
