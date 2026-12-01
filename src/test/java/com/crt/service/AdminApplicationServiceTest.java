package com.crt.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.crt.dto.AdminUsuarioRequest;
import com.crt.entity.Perfil;
import com.crt.entity.Usuario;
import com.crt.repository.*;
import com.crt.security.UsuarioAtual;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminApplicationServiceTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final HistoricoCarteiraRepository historico = mock(HistoricoCarteiraRepository.class);
    private final CarteiraRepository carteiras = mock(CarteiraRepository.class);
    private final AcaoRepository acoes = mock(AcaoRepository.class);
    private final CorretoraRepository corretoras = mock(CorretoraRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UsuarioAtual atual = mock(UsuarioAtual.class);
    private final AdminApplicationService service =
            new AdminApplicationService(
                    usuarios, historico, carteiras, acoes, corretoras, encoder, atual);
    private Usuario admin;
    private Usuario titular;

    @BeforeEach
    void preparar() {
        admin =
                Usuario.builder()
                        .id(1L)
                        .nome("Administrador")
                        .email("admin@example.invalid")
                        .perfil(Perfil.ADMIN)
                        .build();
        titular =
                Usuario.builder()
                        .id(2L)
                        .nome("Titular")
                        .email("titular@example.invalid")
                        .cpf("10000000001")
                        .senha(UUID.randomUUID().toString())
                        .build();
        when(atual.obter()).thenReturn(admin);
        when(usuarios.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(usuarios.findById(titular.getId())).thenReturn(Optional.of(titular));
        when(usuarios.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"cpf", "senha", "ambos"})
    void cadastroExigeCpfESenha(String ausente) {
        var request =
                new AdminUsuarioRequest(
                        titular.getNome(),
                        titular.getEmail(),
                        ausente.equals("senha") ? titular.getCpf() : null,
                        ausente.equals("cpf") ? UUID.randomUUID().toString() : null,
                        Perfil.USER);

        assertThatThrownBy(() -> service.cadastrar(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("CPF e senha são obrigatórios");
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(encoder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"espacos", "utf8"})
    void rejeitaSenhaEmBrancoOuAcimaDoLimiteDeBytes(String caso) {
        var senha = caso.equals("espacos") ? " ".repeat(12) : "á".repeat(37);
        var request =
                new AdminUsuarioRequest(
                        titular.getNome(),
                        titular.getEmail(),
                        titular.getCpf(),
                        senha,
                        Perfil.USER);

        assertThatThrownBy(() -> service.cadastrar(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Senha inválida");
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(encoder);
    }

    @ParameterizedTest
    @EnumSource(Perfil.class)
    void cadastroDefinePerfilECodificaSenha(Perfil perfil) {
        var senha = UUID.randomUUID().toString();
        var hash = UUID.randomUUID().toString();
        when(encoder.encode(senha)).thenReturn(hash);
        var request =
                new AdminUsuarioRequest(
                        "  Nova conta  ", "nova@example.invalid", "10000000002", senha, perfil);

        var resultado = service.cadastrar(request);

        assertThat(resultado.nome()).isEqualTo("Nova conta");
        assertThat(resultado.perfil()).isEqualTo(perfil.name());
        var captor = org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getSenha()).isEqualTo(hash).isNotEqualTo(senha);
        assertThat(captor.getValue().getCpf()).isEqualTo(request.cpf());
    }

    @Test
    void editarNomePreservaCredenciaisESessoes() {
        var senha = titular.getSenha();
        titular.setVersaoSessao(UUID.randomUUID().toString());
        var sessao = titular.getVersaoSessao();
        var request =
                new AdminUsuarioRequest("Novo nome", titular.getEmail(), null, null, Perfil.USER);

        var resultado = service.editar(titular.getId(), request);

        assertThat(resultado.nome()).isEqualTo("Novo nome");
        assertThat(titular.getCpf()).isEqualTo("10000000001");
        assertThat(titular.getSenha()).isEqualTo(senha);
        assertThat(titular.getVersaoSessao()).isEqualTo(sessao);
        verifyNoInteractions(encoder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"email", "perfil", "senha"})
    void alterarCredenciaisOuPerfilRevogaSessoesAnteriores(String campo) {
        var senha = campo.equals("senha") ? UUID.randomUUID().toString() : null;
        var email = campo.equals("email") ? "novo@example.invalid" : titular.getEmail();
        var perfil = campo.equals("perfil") ? Perfil.ADMIN : Perfil.USER;
        var hash = UUID.randomUUID().toString();
        titular.setVersaoSessao(UUID.randomUUID().toString());
        var sessaoAnterior = titular.getVersaoSessao();
        if (senha != null) {
            when(encoder.encode(senha)).thenReturn(hash);
        }
        var request =
                new AdminUsuarioRequest(titular.getNome(), email, titular.getCpf(), senha, perfil);

        var resultado = service.editar(titular.getId(), request);

        assertThat(resultado.email()).isEqualTo(email);
        assertThat(resultado.perfil()).isEqualTo(perfil.name());
        assertThat(titular.getVersaoSessao()).isNotBlank().isNotEqualTo(sessaoAnterior);
        if (senha != null) {
            assertThat(titular.getSenha()).isEqualTo(hash);
        }
    }

    @Test
    void administradorPodeEditarProprioNomeMantendoPerfil() {
        var request =
                new AdminUsuarioRequest("Novo nome", admin.getEmail(), null, null, Perfil.ADMIN);

        assertThat(service.editar(admin.getId(), request).nome()).isEqualTo("Novo nome");
        assertThat(admin.getPerfil()).isEqualTo(Perfil.ADMIN);
    }

    @Test
    void administradorNaoPodeRebaixarNemExcluirPropriaConta() {
        var request =
                new AdminUsuarioRequest(admin.getNome(), admin.getEmail(), null, null, Perfil.USER);

        assertThatThrownBy(() -> service.editar(admin.getId(), request))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.excluir(admin.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(admin.getPerfil()).isEqualTo(Perfil.ADMIN);
        verify(usuarios, never()).saveAndFlush(any());
        verify(usuarios, never()).delete(any());
        verifyNoInteractions(historico, carteiras, acoes, corretoras);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void impedeEscritaSeAdministradorFoiRemovidoOuRebaixado(boolean removido) {
        var atualizado = Usuario.builder().id(admin.getId()).perfil(Perfil.USER).build();
        when(usuarios.findById(admin.getId()))
                .thenReturn(removido ? Optional.empty() : Optional.of(atualizado));

        assertThatThrownBy(() -> service.excluir(titular.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verify(usuarios).bloquearInicializacaoAdmin();
        verify(usuarios, never()).delete(any());
        verifyNoInteractions(historico, carteiras, acoes, corretoras);
    }

    @Test
    void excluirContaRemoveDependenciasAntesDoTitular() {
        service.excluir(titular.getId());

        var ordem = inOrder(historico, carteiras, acoes, corretoras, usuarios);
        ordem.verify(historico).excluirDoUsuario(titular.getId());
        ordem.verify(carteiras).excluirDoUsuario(titular.getId());
        ordem.verify(acoes).excluirDoUsuario(titular.getId());
        ordem.verify(corretoras).excluirDoUsuario(titular.getId());
        ordem.verify(usuarios).delete(titular);
    }
}
