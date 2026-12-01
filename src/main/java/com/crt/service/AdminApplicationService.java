package com.crt.service;

import com.crt.dto.AdminUsuarioRequest;
import com.crt.dto.UsuarioResponse;
import com.crt.dto.UsuariosPageResponse;
import com.crt.entity.Perfil;
import com.crt.entity.Usuario;
import com.crt.exception.RecursoNaoEncontradoException;
import com.crt.repository.*;
import com.crt.security.UsuarioAtual;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminApplicationService {
    private static final int MAX_PAGE_SIZE = 100;
    private final UsuarioRepository usuarios;
    private final HistoricoCarteiraRepository historico;
    private final CarteiraRepository carteiras;
    private final AcaoRepository acoes;
    private final CorretoraRepository corretoras;
    private final PasswordEncoder encoder;
    private final UsuarioAtual usuarioAtual;

    @Transactional(readOnly = true)
    public UsuariosPageResponse listarUsuarios(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Paginacao invalida");
        }
        var resultado = usuarios.findAll(PageRequest.of(page, size, Sort.by("id")));
        return new UsuariosPageResponse(
                resultado.stream().map(UsuarioResponse::from).toList(),
                page,
                size,
                resultado.getTotalElements(),
                resultado.getTotalPages());
    }

    @Transactional(readOnly = true)
    public UsuarioResponse consultar(Long id) {
        return UsuarioResponse.from(buscar(id));
    }

    @Transactional
    public UsuarioResponse cadastrar(AdminUsuarioRequest request) {
        validarAdministradorAtual();
        if (request.cpf() == null || request.senha() == null) {
            throw new IllegalArgumentException("CPF e senha são obrigatórios");
        }
        var usuario = new Usuario();
        aplicar(usuario, request);
        return UsuarioResponse.from(usuarios.saveAndFlush(usuario));
    }

    @Transactional
    public UsuarioResponse editar(Long id, AdminUsuarioRequest request) {
        validarAdministradorAtual();
        var usuario = buscar(id);
        if (usuarioAtual.obter().getId().equals(id) && request.perfil() != Perfil.ADMIN) {
            throw new IllegalArgumentException("O administrador não pode alterar o próprio perfil");
        }
        if (!usuario.getEmail().equals(request.email())
                || usuario.getPerfil() != request.perfil()
                || request.senha() != null) {
            usuario.setVersaoSessao(UUID.randomUUID().toString());
        }
        aplicar(usuario, request);
        return UsuarioResponse.from(usuarios.saveAndFlush(usuario));
    }

    @Transactional
    public void excluir(Long id) {
        validarAdministradorAtual();
        if (usuarioAtual.obter().getId().equals(id)) {
            throw new IllegalArgumentException("O administrador não pode excluir a própria conta");
        }
        var usuario = buscar(id);
        historico.excluirDoUsuario(id);
        carteiras.excluirDoUsuario(id);
        acoes.excluirDoUsuario(id);
        corretoras.excluirDoUsuario(id);
        usuarios.delete(usuario);
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
    }

    private void validarAdministradorAtual() {
        usuarios.bloquearInicializacaoAdmin();
        if (usuarios.findById(usuarioAtual.obter().getId())
                .filter(usuario -> usuario.getPerfil() == Perfil.ADMIN)
                .isEmpty()) {
            throw new org.springframework.security.access.AccessDeniedException("Acesso restrito");
        }
    }

    private void aplicar(Usuario usuario, AdminUsuarioRequest request) {
        usuario.setNome(request.nome().strip());
        usuario.setEmail(request.email());
        usuario.setPerfil(request.perfil());
        if (request.cpf() != null) {
            usuario.setCpf(request.cpf());
        }
        if (request.senha() != null) {
            if (request.senha().isBlank()
                    || request.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalArgumentException("Senha inválida");
            }
            usuario.setSenha(encoder.encode(request.senha()));
        }
    }
}
