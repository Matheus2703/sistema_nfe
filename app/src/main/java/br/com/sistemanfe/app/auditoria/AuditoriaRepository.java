package br.com.sistemanfe.app.auditoria;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {

    List<Auditoria> findTop20ByEmpresaIdOrderByEmDesc(Long empresaId);
}
