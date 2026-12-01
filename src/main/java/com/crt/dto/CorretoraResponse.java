package com.crt.dto;

import com.crt.entity.Corretora;
import java.time.LocalDateTime;
import java.util.List;

public record CorretoraResponse(
        Long id,
        String cnpj,
        String razaoSocial,
        String nomeFantasia,
        String cep,
        String logradouro,
        String bairro,
        String cidade,
        String uf,
        Boolean validadaNaCvm,
        LocalDateTime dataCadastro,
        List<AcaoResponse> acoes,
        boolean catalogo) {
    public static CorretoraResponse from(Corretora corretora, Long usuarioId) {
        return new CorretoraResponse(
                corretora.getId(),
                corretora.getCnpj(),
                corretora.getRazaoSocial(),
                corretora.getNomeFantasia(),
                corretora.getCep(),
                corretora.getLogradouro(),
                corretora.getBairro(),
                corretora.getCidade(),
                corretora.getUf(),
                corretora.getValidadaNaCvm(),
                corretora.getDataCadastro(),
                corretora.getAcoes().stream()
                        .filter(
                                acao ->
                                        acao.getUsuario() == null
                                                || acao.getUsuario().getId().equals(usuarioId))
                        .map(AcaoResponse::from)
                        .toList(),
                corretora.getCatalogoCnpj() != null);
    }
}
