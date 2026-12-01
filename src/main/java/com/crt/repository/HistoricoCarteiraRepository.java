package com.crt.repository;

import com.crt.entity.HistoricoCarteira;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoCarteiraRepository extends JpaRepository<HistoricoCarteira, Long> {
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "delete from HistoricoCarteira h where h.usuario.id = :id")
    void excluirDoUsuario(Long id);

    List<HistoricoCarteira> findByCarteiraId(Long carteiraId);

    List<HistoricoCarteira> findByUsuarioId(Long usuarioId);

    Optional<HistoricoCarteira> findByIdAndUsuarioId(Long id, Long usuarioId);

    List<HistoricoCarteira> findByCarteiraIdAndUsuarioId(Long carteiraId, Long usuarioId);
}
