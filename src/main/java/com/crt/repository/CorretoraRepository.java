package com.crt.repository;

import com.crt.entity.Corretora;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorretoraRepository extends JpaRepository<Corretora, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    List<Corretora> findByUsuarioIdOrUsuarioIsNull(Long usuarioId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    Optional<Corretora> findByCatalogoCnpj(String cnpj);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    Optional<Corretora> findByIdAndUsuarioIsNull(Long id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from Corretora c where c.id = :id")
    void excluirSemCascata(Long id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "delete from Corretora c where c.usuario.id = :id")
    void excluirDoUsuario(Long id);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    Optional<Corretora> findByCnpj(String cnpj);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    Optional<Corretora> findByCnpjAndUsuarioId(String cnpj, Long usuarioId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    List<Corretora> findByUsuarioId(Long usuarioId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"acoes"})
    Optional<Corretora> findByIdAndUsuarioId(Long id, Long usuarioId);
}
