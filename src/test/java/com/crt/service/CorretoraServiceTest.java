package com.crt.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.crt.adapter.cep.CepService;
import com.crt.adapter.cnpj.CnpjService;
import com.crt.dto.*;
import com.crt.entity.*;
import com.crt.repository.CorretoraRepository;
import com.crt.security.UsuarioAtual;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestTemplate;

class CorretoraServiceTest {
    RestTemplate rest = mock(RestTemplate.class);
    CnpjService cnpj = mock(CnpjService.class);
    CepService cep = mock(CepService.class);
    CorretoraRepository repo = mock(CorretoraRepository.class);
    UsuarioAtual atual = mock(UsuarioAtual.class);
    CorretoraService service = new CorretoraService(rest, cnpj, cep, repo, atual);

    @BeforeEach
    void preparar() {
        when(atual.obter()).thenReturn(Usuario.builder().id(7L).build());
    }

    @Test
    void cadastraComEnderecoECvm() {
        var dados = new CnpjResponseDTO();
        dados.setCep("15700000");
        dados.setRazao_social("Corretora");
        var endereco = new CepResponseDTO();
        endereco.setLocalidade("Jales");
        when(cnpj.buscar("12345678000190")).thenReturn(dados);
        when(cep.buscar("15700000")).thenReturn(endereco);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        var result = service.cadastrar("12345678000190");
        assertThat(result.getCidade()).isEqualTo("Jales");
        assertThat(result.getValidadaNaCvm()).isTrue();
        assertThat(result.getUsuario()).isNull();
        assertThat(result.getCatalogoCnpj()).isEqualTo("12345678000190");
    }

    @Test
    void cepECvmIndisponiveisNaoImpedemCadastro() {
        var dados = new CnpjResponseDTO();
        dados.setCep("15700000");
        when(cnpj.buscar("12345678000190")).thenReturn(dados);
        when(cep.buscar(anyString())).thenThrow(new IllegalStateException());
        when(rest.getForObject(anyString(), eq(String.class)))
                .thenThrow(new IllegalStateException());
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.cadastrar("12345678000190").getValidadaNaCvm()).isFalse();
    }

    @Test
    void cadastraSemCep() {
        when(cnpj.buscar("12345678000190")).thenReturn(new CnpjResponseDTO());
        service.cadastrar("12345678000190");
        verifyNoInteractions(cep);
    }

    @Test
    void cepVazioNaoConsultaEndereco() {
        var dados = new CnpjResponseDTO();
        dados.setCep("");
        when(cnpj.buscar("12345678000190")).thenReturn(dados);
        service.cadastrar("12345678000190");
        verifyNoInteractions(cep);
    }

    @Test
    void rejeitaDuplicadoEFalhaDeProvedor() {
        when(repo.findByCatalogoCnpj("02332886000104")).thenReturn(Optional.of(new Corretora()));
        assertThatThrownBy(() -> service.cadastrar("02.332.886/0001-04"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        when(cnpj.buscar("12345678000191")).thenThrow(new IllegalStateException("indisponivel"));
        assertThatThrownBy(() -> service.cadastrar("12345678000191"))
                .isInstanceOf(RuntimeException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void consultasPreservamRegistrosDoTitular() {
        var corretora = new Corretora();
        when(repo.findByIdAndUsuarioId(1L, 7L)).thenReturn(Optional.of(corretora));
        when(repo.findByCnpjAndUsuarioId("12345678000190", 7L)).thenReturn(Optional.of(corretora));
        assertThat(service.buscarPorCnpj("12345678000190")).isSameAs(corretora);
        service.listar();
        assertThat(service.buscarPorId(1L)).isSameAs(corretora);
        verify(repo).findByUsuarioIdOrUsuarioIsNull(7L);
        assertThatThrownBy(() -> service.buscarPorId(99L)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.buscarPorCnpj("12345678000192"))
                .isInstanceOf(RuntimeException.class);
    }
}
