package com.crt.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.crt.entity.Corretora;
import com.crt.exception.RecursoNaoEncontradoException;
import com.crt.repository.AcaoRepository;
import com.crt.repository.CorretoraRepository;
import com.crt.security.UsuarioAtual;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class CorretoraApplicationServiceTest {
    private final CorretoraService domain = mock(CorretoraService.class);
    private final CorretoraRepository corretoras = mock(CorretoraRepository.class);
    private final AcaoRepository acoes = mock(AcaoRepository.class);
    private final UsuarioAtual atual = mock(UsuarioAtual.class);
    private final CorretoraApplicationService service =
            new CorretoraApplicationService(domain, corretoras, acoes, atual);

    @Test
    void excluiAtivosAntesDeExcluirCorretoraDoCatalogo() {
        when(corretoras.findByIdAndUsuarioIsNull(1L)).thenReturn(Optional.of(new Corretora()));

        service.deletar(1L);

        var ordem = inOrder(acoes, corretoras);
        ordem.verify(acoes).excluirDaCorretora(1L);
        ordem.verify(corretoras).excluirSemCascata(1L);
    }

    @Test
    void preservaCorretoraComAtivosVinculadosATitulares() {
        when(corretoras.findByIdAndUsuarioIsNull(1L)).thenReturn(Optional.of(new Corretora()));
        when(acoes.existsByCorretoraIdAndUsuarioIsNotNull(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.deletar(1L))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(acoes, never()).excluirDaCorretora(anyLong());
        verify(corretoras, never()).excluirSemCascata(anyLong());
    }

    @Test
    void rejeitaExclusaoDeCorretoraForaDoCatalogo() {
        assertThatThrownBy(() -> service.deletar(1L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verifyNoInteractions(acoes);
        verify(corretoras, never()).excluirSemCascata(anyLong());
    }
}
