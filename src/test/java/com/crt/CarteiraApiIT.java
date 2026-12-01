package com.crt;

import static org.assertj.core.api.Assertions.*;

import com.crt.entity.*;
import com.crt.repository.*;
import com.crt.security.JwtService;
import java.math.BigDecimal;
import java.net.http.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@ActiveProfiles("test")
class CarteiraApiIT {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired CorretoraRepository corretoras;
    @Autowired AcaoRepository acoes;
    @Autowired CarteiraRepository carteiras;

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    HistoricoCarteiraRepository historicos;

    @Autowired JwtService jwt;
    String token;
    String outroToken;
    Long corretoraId;
    Long acaoId;

    record Response(int statusCode, String body) {}

    @Test
    void documentacaoServeSwaggerComSanitizadorCorrigido() throws Exception {
        var response = request("/swagger-ui/swagger-ui-bundle.js", "GET", null, null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("DOMPurify.version=\"3.4.17\"");
    }

    @BeforeEach
    void preparar() {
        historicos.deleteAll();
        carteiras.deleteAll();
        acoes.deleteAll();
        corretoras.deleteAll();
        usuarios.deleteAll();
        var usuario =
                usuarios.save(
                        Usuario.builder()
                                .nome("Teste")
                                .email("teste@example.com")
                                .cpf("12345678901")
                                .senha("hash")
                                .build());
        var outro =
                usuarios.save(
                        Usuario.builder()
                                .nome("Outro")
                                .email("outro@example.com")
                                .cpf("12345678902")
                                .senha("hash")
                                .build());
        token = jwt.generateToken(usuario);
        outroToken = jwt.generateToken(outro);
        var corretora = new Corretora();
        corretora.setCnpj("12345678000190");
        corretora.setCatalogoCnpj(corretora.getCnpj());
        corretora = corretoras.save(corretora);
        corretoraId = corretora.getId();
        var acao = new Acao();
        acao.setCorretora(corretora);
        acao.setTicker("PETR4");
        acao.setMercado("BR");
        acao.setCotacaoAtual(new BigDecimal("30"));
        acao = acoes.save(acao);
        acaoId = acao.getId();
    }

    Response request(String path, String method, String body, String credential) throws Exception {
        var builder =
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(
                                org.springframework.http.HttpMethod.valueOf(method), path)
                        .contentType("application/json");
        if (credential != null) builder.header("Authorization", "Bearer " + credential);
        if (body != null) builder.content(body);
        var result = mvc.perform(builder).andReturn().getResponse();
        return new Response(result.getStatus(), result.getContentAsString());
    }

    String operacao(String tipo, int quantidade) {
        return "{\"corretoraId\":"
                + corretoraId
                + ",\"acaoId\":"
                + acaoId
                + ",\"tipo\":\""
                + tipo
                + "\",\"quantidade\":"
                + quantidade
                + "}";
    }

    @Test
    void corretorasEAtivosAlheiosRetornamNaoEncontradoParaUsuarioEAdmin() throws Exception {
        tornarCatalogoPrivado();
        var outro = usuarios.findByEmail("outro@example.com").orElseThrow();
        for (var perfil : new Perfil[] {Perfil.USER, Perfil.ADMIN}) {
            outro.setPerfil(perfil);
            usuarios.saveAndFlush(outro);
            verificarRecursosPrivadosNaoEncontrados(outroToken, perfil == Perfil.ADMIN ? 404 : 403);
        }
        assertThat(corretoras.existsById(corretoraId)).isTrue();
        assertThat(acoes.findById(acaoId).orElseThrow().getCotacaoAtual())
                .isEqualByComparingTo("30");
    }

    private void tornarCatalogoPrivado() {
        var titular = usuarios.findByEmail("teste@example.com").orElseThrow();
        var corretora = corretoras.findById(corretoraId).orElseThrow();
        corretora.setUsuario(titular);
        corretora.setCatalogoCnpj(null);
        corretoras.saveAndFlush(corretora);
        var acao = acoes.findById(acaoId).orElseThrow();
        acao.setUsuario(titular);
        acoes.saveAndFlush(acao);
    }

    private void verificarRecursosPrivadosNaoEncontrados(String credential, int escrita)
            throws Exception {
        for (var path :
                new String[] {
                    "/corretoras/" + corretoraId,
                    "/corretoras/cnpj/12345678000190",
                    "/acoes/" + acaoId,
                    "/acoes/ticker/PETR4"
                }) {
            assertThat(request(path, "GET", null, credential).statusCode()).isEqualTo(404);
        }
        assertThat(request("/corretoras/" + corretoraId, "DELETE", null, credential).statusCode())
                .isEqualTo(escrita);
        assertThat(
                        request("/acoes/" + acaoId + "/atualizar-cotacao", "PUT", null, credential)
                                .statusCode())
                .isEqualTo(escrita);
    }

    @Test
    void titularConsultaCorretoraComAtivosSemExporEntidadesOuSegredos() throws Exception {
        for (var path :
                new String[] {
                    "/corretoras", "/corretoras/" + corretoraId, "/corretoras/cnpj/12345678000190"
                }) {
            var response = request(path, "GET", null, token);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body())
                    .contains("PETR4")
                    .doesNotContain("senha", "cpf", "password");
        }
    }

    @Test
    void compraVendaEHistoricoAtomico() throws Exception {
        assertThat(request("/carteira/operar", "POST", operacao("COMPRA", 10), token).statusCode())
                .isEqualTo(200);
        var carteira =
                carteiras
                        .findByCorretoraIdAndUsuarioId(
                                corretoraId,
                                usuarios.findByEmail("teste@example.com").orElseThrow().getId())
                        .getFirst();
        assertThat(request("/carteira/operar", "POST", operacao("VENDA", 4), token).statusCode())
                .isEqualTo(200);
        assertThat(carteiras.findById(carteira.getId()).orElseThrow().getQuantidade()).isEqualTo(6);
        assertThat(historicos.count()).isEqualTo(2);
        assertThat(
                        request("/carteira/" + carteira.getId() + "/historico", "GET", null, token)
                                .body())
                .contains("COMPRA", "VENDA")
                .doesNotContain("senha", "cpf", "password");
    }

    @Test
    void impedeIdorEmOperacaoEConsultas() throws Exception {
        tornarCatalogoPrivado();
        assertThat(
                        request("/carteira/operar", "POST", operacao("COMPRA", 10), outroToken)
                                .statusCode())
                .isEqualTo(404);
        assertThat(carteiras.count()).isZero();
        assertThat(historicos.count()).isZero();
        assertThat(request("/carteira/operar", "POST", operacao("COMPRA", 10), token).statusCode())
                .isEqualTo(400);
        var corretora = corretoras.findById(corretoraId).orElseThrow();
        corretora.setUsuario(null);
        corretora.setCatalogoCnpj(corretora.getCnpj());
        corretoras.saveAndFlush(corretora);
        var acao = acoes.findById(acaoId).orElseThrow();
        acao.setUsuario(null);
        acoes.saveAndFlush(acao);
        request("/carteira/operar", "POST", operacao("COMPRA", 10), token);
        var id = carteiras.findAll().getFirst().getId();
        assertThat(request("/carteira/" + id, "GET", null, outroToken).statusCode()).isEqualTo(404);
        assertThat(request("/carteira/" + id + "/historico", "GET", null, outroToken).statusCode())
                .isEqualTo(404);
        assertThat(request("/carteira/corretora/" + corretoraId, "GET", null, outroToken).body())
                .isEqualTo("[]");
        assertThat(request("/carteira", "GET", null, outroToken).body()).isEqualTo("[]");
    }

    @Test
    void validaEntradaESaldoSemPersistenciaParcial() throws Exception {
        for (int quantidade : new int[] {0, -1})
            assertThat(
                            request(
                                            "/carteira/operar",
                                            "POST",
                                            operacao("COMPRA", quantidade),
                                            token)
                                    .statusCode())
                    .isEqualTo(400);
        assertThat(request("/carteira/operar", "POST", operacao("INVALIDA", 1), token).statusCode())
                .isEqualTo(400);
        assertThat(request("/carteira/operar", "POST", "{}", token).statusCode()).isEqualTo(400);
        assertThat(request("/carteira/operar", "POST", operacao("VENDA", 1), token).statusCode())
                .isEqualTo(400);
        assertThat(carteiras.count()).isZero();
        assertThat(historicos.count()).isZero();
    }

    @Test
    void administradorNaoAcessaPatrimonioDeOutroTitular() throws Exception {
        var admin = usuarios.findByEmail("outro@example.com").orElseThrow();
        admin.setPerfil(Perfil.ADMIN);
        usuarios.saveAndFlush(admin);
        request("/carteira/operar", "POST", operacao("COMPRA", 1), token);
        var id = carteiras.findAll().getFirst().getId();
        assertThat(request("/carteira/" + id, "GET", null, outroToken).statusCode()).isEqualTo(404);
        assertThat(request("/carteira", "GET", null, outroToken).body()).isEqualTo("[]");
    }

    @Test
    void exigeTokenERejeitaTokenMalformado() throws Exception {
        assertThat(request("/carteira", "GET", null, null).statusCode()).isEqualTo(401);
        assertThat(request("/carteira", "GET", null, "invalido").statusCode()).isEqualTo(401);
        assertThat(request("/actuator/health", "GET", null, null).statusCode()).isEqualTo(200);
        assertThat(request("/actuator/env", "GET", null, token).statusCode()).isEqualTo(404);
    }

    @Test
    void metricasExigemTokenEInfoPermaneceDesativado() throws Exception {
        assertThat(request("/actuator/prometheus", "GET", null, null).statusCode()).isEqualTo(401);
        assertThat(request("/actuator/prometheus", "GET", null, "invalido").statusCode())
                .isEqualTo(401);
        assertThat(request("/actuator/prometheus", "GET", null, token).statusCode()).isEqualTo(403);
        var administrador =
                usuarios.save(
                        Usuario.builder()
                                .nome("Administrador")
                                .email("operacao@example.invalid")
                                .cpf("10000000003")
                                .senha("hash-nao-utilizado")
                                .perfil(com.crt.entity.Perfil.ADMIN)
                                .build());
        var metricas =
                request("/actuator/prometheus", "GET", null, jwt.generateToken(administrador));
        assertThat(metricas.statusCode()).isEqualTo(200);
        assertThat(metricas.body()).contains("jvm_").doesNotContain(token, "teste@example.com");
        assertThat(request("/actuator/info", "GET", null, token).statusCode()).isEqualTo(404);
    }

    @Test
    void consultaAcoesECorretorasDoUsuario() throws Exception {
        assertThat(request("/acoes", "GET", null, token).body()).contains("PETR4");
        assertThat(request("/acoes/" + acaoId, "GET", null, token).statusCode()).isEqualTo(200);
        assertThat(request("/acoes/ticker/PETR4", "GET", null, token).statusCode()).isEqualTo(200);
        assertThat(request("/corretoras", "GET", null, token).body()).contains("12345678000190");
        assertThat(request("/corretoras/" + corretoraId, "GET", null, token).statusCode())
                .isEqualTo(200);
        assertThat(request("/corretoras/cnpj/12345678000190", "GET", null, token).statusCode())
                .isEqualTo(200);
        assertThat(request("/acoes", "GET", null, outroToken).body()).contains("PETR4");
    }

    @Test
    void usuarioOperaAtivoDoCatalogoMasNaoPodeCadastraLo() throws Exception {
        assertThat(request("/acoes", "GET", null, outroToken).body()).contains("PETR4");
        assertThat(request("/corretoras", "GET", null, outroToken).body())
                .contains("12345678000190");
        assertThat(request("/acoes", "POST", "{}", outroToken).statusCode()).isEqualTo(403);
        assertThat(request("/corretoras", "POST", "{}", outroToken).statusCode()).isEqualTo(403);
        assertThat(
                        request("/carteira/operar", "POST", operacao("COMPRA", 2), outroToken)
                                .statusCode())
                .isEqualTo(200);
        assertThat(request("/carteira", "GET", null, token).body()).isEqualTo("[]");
    }

    @Test
    void administradorGerenciaContasEExclusaoPreservaCatalogo() throws Exception {
        var admin = usuarios.findByEmail("teste@example.com").orElseThrow();
        admin.setPerfil(Perfil.ADMIN);
        usuarios.saveAndFlush(admin);
        var email = "administracao@example.invalid";
        var senhaGerada = java.util.UUID.randomUUID().toString();
        var dados =
                """
                {"nome":"Conta de teste","email":"%s","cpf":"12345678903","senha":"%s","perfil":"ADMIN"}
                """
                        .formatted(email, senhaGerada);
        assertThat(request("/admin/usuarios", "POST", dados, outroToken).statusCode())
                .isEqualTo(403);
        assertThat(request("/admin/usuarios", "POST", dados, token).statusCode()).isEqualTo(201);
        var criado = usuarios.findByEmail(email).orElseThrow();
        var url = "/admin/usuarios/" + criado.getId();
        var consulta = request(url, "GET", null, token);
        assertThat(consulta.statusCode()).isEqualTo(200);
        assertThat(consulta.body()).contains("ADMIN").doesNotContain("cpf", "senha");
        var edicao =
                """
                {"nome":"Nome editado","email":"%s","perfil":"USER"}
                """
                        .formatted(email);
        assertThat(request(url, "PUT", edicao, token).statusCode()).isEqualTo(200);
        criado = usuarios.findById(criado.getId()).orElseThrow();
        assertThat(criado.getNome()).isEqualTo("Nome editado");
        assertThat(criado.getPerfil()).isEqualTo(Perfil.USER);
        var criadoToken = jwt.generateToken(criado);
        assertThat(
                        request("/carteira/operar", "POST", operacao("COMPRA", 2), criadoToken)
                                .statusCode())
                .isEqualTo(200);
        assertThat(request(url, "DELETE", null, token).statusCode()).isEqualTo(204);
        assertThat(request(url, "GET", null, token).statusCode()).isEqualTo(404);
        assertThat(request("/auth/me", "GET", null, criadoToken).statusCode()).isEqualTo(401);
        assertThat(carteiras.count()).isZero();
        assertThat(historicos.count()).isZero();
        assertThat(acoes.existsById(acaoId)).isTrue();
        assertThat(corretoras.existsById(corretoraId)).isTrue();
    }

    @Test
    void cadastroLoginEValidacao() throws Exception {
        var registration =
                "{\"nome\":\"Novo\",\"email\":\"novo@example.com\",\"cpf\":\"12345678903\",\"senha\":\"Senha-forte-123!\"}";
        assertThat(request("/auth/register", "POST", registration, null).statusCode())
                .isEqualTo(200);
        assertThat(
                        request(
                                        "/auth/login",
                                        "POST",
                                        "{\"login\":\"novo@example.com\",\"senha\":\"Senha-forte-123!\"}",
                                        null)
                                .statusCode())
                .isEqualTo(200);
        assertThat(
                        request(
                                        "/auth/login",
                                        "POST",
                                        "{\"login\":\"12345678903\",\"senha\":\"Senha-forte-123!\"}",
                                        null)
                                .statusCode())
                .isEqualTo(200);
        assertThat(
                        request(
                                        "/auth/login",
                                        "POST",
                                        "{\"login\":\"novo@example.com\",\"senha\":\"errada\"}",
                                        null)
                                .statusCode())
                .isEqualTo(401);
        assertThat(request("/auth/register", "POST", "{}", null).statusCode()).isEqualTo(400);
    }

    @Test
    void falhaNoHistoricoRevertePosicao() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalStateException("simulated"))
                .when(historicos)
                .save(org.mockito.ArgumentMatchers.any(HistoricoCarteira.class));
        assertThat(request("/carteira/operar", "POST", operacao("COMPRA", 10), token).statusCode())
                .isEqualTo(500);
        assertThat(carteiras.count()).isZero();
        assertThat(historicos.count()).isZero();
    }

    @Test
    void versaoImpedeAtualizacaoPerdida() throws Exception {
        request("/carteira/operar", "POST", operacao("COMPRA", 10), token);
        var id = carteiras.findAll().getFirst().getId();
        var primeira = carteiras.findById(id).orElseThrow();
        var segunda = carteiras.findById(id).orElseThrow();
        primeira.setQuantidade(9);
        carteiras.saveAndFlush(primeira);
        segunda.setQuantidade(8);
        assertThatThrownBy(() -> carteiras.saveAndFlush(segunda))
                .isInstanceOf(
                        org.springframework.orm.ObjectOptimisticLockingFailureException.class);
        assertThat(carteiras.findById(id).orElseThrow().getQuantidade()).isEqualTo(9);
    }

    @Test
    void rejeitaPrecoComMaisDeDuasCasas() throws Exception {
        var json = operacao("COMPRA", 10).replace("}", ",\"precoUnitario\":0.001}");
        assertThat(request("/carteira/operar", "POST", json, token).statusCode()).isEqualTo(400);
        assertThat(carteiras.count()).isZero();
        assertThat(historicos.count()).isZero();
    }

    @Test
    void erroUsaProblemDetail() throws Exception {
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/carteira/operar")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isBadRequest())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                                .contentTypeCompatibleWith(
                                        org.springframework.http.MediaType
                                                .APPLICATION_PROBLEM_JSON));
    }

    @Test
    void requisicaoComCookieSemBearerMantemProtecaoCsrf() throws Exception {
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/carteira/operar")
                                .cookie(new jakarta.servlet.http.Cookie("SESSION", "laboratorio"))
                                .contentType("application/json")
                                .content(operacao("COMPRA", 1)))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isForbidden());
        assertThat(carteiras.count()).isZero();
    }
}
