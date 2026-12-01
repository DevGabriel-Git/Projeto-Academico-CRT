package com.crt.service;

import com.crt.adapter.acao.BrapiService;
import com.crt.entity.Acao;
import com.crt.entity.Corretora;
import com.crt.entity.Usuario;
import com.crt.exception.RecursoNaoEncontradoException;
import com.crt.repository.AcaoRepository;
import com.crt.repository.CorretoraRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AcaoService {
    private final AcaoRepository repository;
    private final BrapiService brapiAcaoService;
    private final CotacaoService cotacaoService;
    private final CorretoraRepository corretoraRepository;
    private final com.crt.security.UsuarioAtual usuarioAtual;

    private Usuario getAuthenticatedUser() {
        return usuarioAtual.obter();
    }

    public Acao cadastrar(String ticker, String mercado, String cnpj) {
        ticker = ticker.strip().toUpperCase(java.util.Locale.ROOT);
        mercado = mercado.strip().toUpperCase(java.util.Locale.ROOT);
        if (!ticker.matches("[A-Z0-9.^-]{1,20}")) {
            throw new IllegalArgumentException("Ticker inválido");
        }
        Corretora corretora =
                corretoraRepository
                        .findByCatalogoCnpj(CorretoraService.normalizarCnpj(cnpj))
                        .orElseThrow(
                                () ->
                                        new RecursoNaoEncontradoException(
                                                "Corretora não encontrada"));
        if (repository.existsByCorretoraIdAndTickerCatalogoAndMercado(
                corretora.getId(), ticker, mercado)) {
            throw new IllegalArgumentException("Ticker já cadastrado nesta corretora");
        }
        Acao acao = cotacaoService.buscar(mercado, ticker);
        acao.setTickerCatalogo(acao.getTicker());
        acao.setCorretora(corretora);
        return repository.save(acao);
    }

    public List<Acao> listar() {
        return repository.findByUsuarioIdOrUsuarioIsNull(getAuthenticatedUser().getId());
    }

    public List<com.crt.dto.AcaoDisponivelDTO> listarDisponiveis() {
        List<String> brapiList = brapiAcaoService.listarDisponiveis();
        List<com.crt.dto.AcaoDisponivelDTO> result = new java.util.ArrayList<>();

        // Add hardcoded top US stocks
        String[] topUsStocks = {"AAPL", "MSFT", "GOOGL", "AMZN", "META", "TSLA", "NVDA", "NFLX"};
        for (String usTicker : topUsStocks) {
            result.add(new com.crt.dto.AcaoDisponivelDTO(usTicker, "EUA"));
        }

        // Add Brazilian stocks
        for (String brTicker : brapiList) {
            result.add(new com.crt.dto.AcaoDisponivelDTO(brTicker, "BR"));
        }

        return result;
    }

    public Acao buscarPorId(Long id) {
        return repository
                .findByIdAndUsuarioId(id, getAuthenticatedUser().getId())
                .or(() -> repository.findByIdAndUsuarioIsNull(id))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ação não encontrada"));
    }

    public Acao buscarPorTicker(String ticker) {
        return repository
                .findByTickerAndUsuarioId(ticker, getAuthenticatedUser().getId())
                .or(() -> repository.findFirstByTickerAndUsuarioIsNullOrderById(ticker))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ticker não encontrado"));
    }

    public Acao atualizarCotacao(Long id) {
        Acao acao =
                repository
                        .findByIdAndUsuarioIsNull(id)
                        .orElseThrow(
                                () ->
                                        new RecursoNaoEncontradoException(
                                                "Ativo não encontrado no catálogo"));
        Acao atualizada = cotacaoService.buscar(acao.getMercado(), acao.getTicker());
        acao.setCotacaoAtual(atualizada.getCotacaoAtual());
        acao.setDataHoraCotacao(LocalDateTime.now());
        return repository.save(acao);
    }
}
