package br.com.sistemanfe.app.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @EntityGraph(attributePaths = "empresas")
    Optional<Usuario> findByLogin(String login);

    @EntityGraph(attributePaths = "empresas")
    Optional<Usuario> findWithEmpresasById(Long id);

    List<Usuario> findAllByOrderByNomeAsc();

    boolean existsByLogin(String login);
}
