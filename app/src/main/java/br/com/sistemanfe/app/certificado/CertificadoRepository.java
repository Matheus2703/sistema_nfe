package br.com.sistemanfe.app.certificado;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CertificadoRepository extends JpaRepository<CertificadoGuardado, Long> {

    Optional<CertificadoGuardado> findByEmpresaIdAndAtivoTrue(Long empresaId);
}
