package com.crt.repository;

import com.crt.entity.Acao;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcaoRepository extends JpaRepository<Acao, Long> {
    List<Acao> findByUsuarioIdOrUsuarioIsNull(Long usuarioId);

    Optional<Acao> findByIdAndUsuarioIsNull(Long id);

    Optional<Acao> findFirstByTickerAndUsuarioIsNullOrderById(String ticker);

    boolean existsByCorretoraIdAndTickerCatalogoAndMercado(
            Long corretoraId, String ticker, String mercado);

    boolean existsByCorretoraIdAndUsuarioIsNotNull(Long corretoraId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from Acao a where a.corretora.id = :id")
    void excluirDaCorretora(Long id);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from Acao a where a.usuario.id = :id")
    void excluirDoUsuario(Long id);

    Optional<Acao> findByTicker(String ticker);

    Optional<Acao> findByTickerAndUsuarioId(String ticker, Long usuarioId);

    List<Acao> findByUsuarioId(Long usuarioId);

    Optional<Acao> findByIdAndUsuarioId(Long id, Long usuarioId);
}
