package com.crt.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.crt.adapter.acao.BrapiService;
import com.crt.entity.*;
import com.crt.repository.*;
import com.crt.security.UsuarioAtual;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;

class AcaoServiceTest {
    AcaoRepository repo = mock(AcaoRepository.class);
    BrapiService brapi = mock(BrapiService.class);
    CotacaoService cotacoes = mock(CotacaoService.class);
    CorretoraRepository corretoras = mock(CorretoraRepository.class);
    UsuarioAtual atual = mock(UsuarioAtual.class);
    AcaoService service = new AcaoService(repo, brapi, cotacoes, corretoras, atual);

    @BeforeEach
    void preparar() {
        when(atual.obter()).thenReturn(Usuario.builder().id(7L).build());
    }

    @Test
    void cadastraNoCatalogoComProvedor() {
        var corretora = new Corretora();
        corretora.setId(1L);
        var acao = new Acao();
        when(corretoras.findByCatalogoCnpj("12345678000190")).thenReturn(Optional.of(corretora));
        when(cotacoes.buscar("BR", "PETR4")).thenReturn(acao);
        when(repo.save(acao)).thenReturn(acao);
        assertThat(service.cadastrar("PETR4", "BR", "12345678000190")).isSameAs(acao);
        assertThat(acao.getUsuario()).isNull();
        assertThat(acao.getCorretora()).isSameAs(corretora);
    }

    @Test
    void rejeitaDuplicadoECorretoraAusente() {
        var corretora = new Corretora();
        corretora.setId(1L);
        when(corretoras.findByCatalogoCnpj("12345678000190")).thenReturn(Optional.of(corretora));
        when(repo.existsByCorretoraIdAndTickerCatalogoAndMercado(1L, "PETR4", "BR"))
                .thenReturn(true);
        assertThatThrownBy(() -> service.cadastrar("PETR4", "BR", "12345678000190"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.cadastrar("VALE3", "BR", "12345678000192"))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(cotacoes);
    }

    @Test
    void consultasEAtualizacao() {
        var acao = new Acao();
        acao.setMercado("BR");
        acao.setTicker("PETR4");
        var cotacao = new Acao();
        cotacao.setCotacaoAtual(new BigDecimal("42.00"));
        when(repo.findByIdAndUsuarioIsNull(1L)).thenReturn(Optional.of(acao));
        when(repo.findByTickerAndUsuarioId("PETR4", 7L)).thenReturn(Optional.of(acao));
        when(cotacoes.buscar("BR", "PETR4")).thenReturn(cotacao);
        assertThat(service.buscarPorTicker("PETR4")).isSameAs(acao);
        service.listar();
        service.atualizarCotacao(1L);
        assertThat(acao.getCotacaoAtual()).isEqualByComparingTo("42.00");
        assertThat(acao.getDataHoraCotacao()).isNotNull();
        verify(repo).findByUsuarioIdOrUsuarioIsNull(7L);
        assertThatThrownBy(() -> service.buscarPorId(99L)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.buscarPorTicker("INVALIDO"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void listaDisponiveisDeAmbosMercados() {
        when(brapi.listarDisponiveis()).thenReturn(List.of("PETR4"));
        assertThat(service.listarDisponiveis()).hasSize(9);
    }
}
