package com.crt.service;

import com.crt.dto.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Public contract boundary: domain entities remain inside the service layer. */
@Service
@RequiredArgsConstructor
public class CorretoraApplicationService {
    private final CorretoraService domain;
    private final com.crt.repository.CorretoraRepository corretoras;
    private final com.crt.repository.AcaoRepository acoes;
    private final com.crt.security.UsuarioAtual usuarioAtual;

    public CorretoraResponse cadastrar(String cnpj) {
        return CorretoraResponse.from(domain.cadastrar(cnpj), usuarioAtual.obter().getId());
    }

    public List<CorretoraResponse> listar() {
        var usuarioId = usuarioAtual.obter().getId();
        return domain.listar().stream()
                .map(corretora -> CorretoraResponse.from(corretora, usuarioId))
                .toList();
    }

    public CorretoraResponse buscarPorId(Long id) {
        return CorretoraResponse.from(domain.buscarPorId(id), usuarioAtual.obter().getId());
    }

    public CorretoraResponse buscarPorCnpj(String cnpj) {
        return CorretoraResponse.from(domain.buscarPorCnpj(cnpj), usuarioAtual.obter().getId());
    }

    @org.springframework.transaction.annotation.Transactional
    public void deletar(Long id) {
        corretoras
                .findByIdAndUsuarioIsNull(id)
                .orElseThrow(
                        () ->
                                new com.crt.exception.RecursoNaoEncontradoException(
                                        "Corretora não encontrada no catálogo"));
        if (acoes.existsByCorretoraIdAndUsuarioIsNotNull(id)) {
            throw new org.springframework.dao.DataIntegrityViolationException(
                    "A corretora tem ativos vinculados a titulares");
        }
        acoes.excluirDaCorretora(id);
        corretoras.excluirSemCascata(id);
    }
}
