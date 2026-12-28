package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cada rota x sem token, VOLUNTARIO, ONG e ADMIN. */
class MatrizDeAcessoTest extends IntegrationTest {

    record Rota(HttpMethod metodo, String caminho, Object corpo, int semToken, int voluntario, int ong, int admin) {
    }

    record Caso(Rota rota, String papel, int esperado) {
        @Override
        public String toString() {
            return "%s %s | %s -> %d".formatted(rota.metodo, rota.caminho, papel, esperado);
        }
    }

    private static final Object NOVA_CONTA = cadastro("nova@teste.com", SENHA);
    private static final Object LOGIN = Map.of("email", "conta@teste.com", "senha", SENHA);
    // nome, email e senha só são exigidos pela versão antiga da API; a atual os ignora.
    private static final Object PERFIL = Map.of("nome", "Conta Teste", "email", "voluntario@teste.com",
            "senha", SENHA, "cidade", "Campina Grande", "estado", "PB", "habilidades", List.of(1), "causas", List.of(1));

    private static final List<Rota> MATRIZ = List.of(
            //                                                                 sem  VOL  ONG  ADMIN
            new Rota(HttpMethod.POST, "/auth/register", NOVA_CONTA,            200, 200, 200, 200),
            new Rota(HttpMethod.POST, "/auth/login", LOGIN,                    200, 200, 200, 200),
            new Rota(HttpMethod.POST, "/auth/logout", null,                    401, 204, 204, 204),
            new Rota(HttpMethod.GET, "/users", null,                           401, 403, 403, 200),
            new Rota(HttpMethod.POST, "/users", NOVA_CONTA,                    401, 403, 403, 201),
            new Rota(HttpMethod.POST, "/users/register/admin", NOVA_CONTA,     401, 403, 403, 200),
            new Rota(HttpMethod.POST, "/users/register/ong", NOVA_CONTA,       401, 403, 403, 200),
            new Rota(HttpMethod.POST, "/voluntarios/me/perfil", PERFIL,        401, 201, 403, 403),
            new Rota(HttpMethod.PUT, "/voluntarios/me/perfil", PERFIL,         401, 200, 403, 403),
            new Rota(HttpMethod.GET, "/causas", null,                          401, 200, 200, 200),
            new Rota(HttpMethod.GET, "/habilidades", null,                     401, 200, 200, 200),
            new Rota(HttpMethod.GET, "/voluntarios/me", null,                  401, 200, 403, 403),
            new Rota(HttpMethod.GET, "/voluntarios", null,                     401, 403, 200, 200),
            new Rota(HttpMethod.GET, "/swagger-ui.html", null,                 302, 302, 302, 302),
            new Rota(HttpMethod.GET, "/swagger-ui/index.html", null,           200, 200, 200, 200),
            new Rota(HttpMethod.GET, "/api-docs", null,                        200, 200, 200, 200),
            new Rota(HttpMethod.GET, "/rota-inexistente", null,                401, 404, 404, 404));

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapeamentos;

    static Stream<Caso> casos() {
        return MATRIZ.stream().flatMap(r -> Stream.of(
                new Caso(r, null, r.semToken), new Caso(r, "VOLUNTARIO", r.voluntario),
                new Caso(r, "ONG", r.ong), new Caso(r, "ADMIN", r.admin)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void respeitaMatriz(Caso caso) throws Exception {
        criarConta("conta@teste.com", "VOLUNTARIO");
        // Um perfil completo existe no banco: as leituras precisam carregar habilidades e causas.
        criarPerfil(criarConta("comperfil@teste.com", "VOLUNTARIO"));

        String token = null;
        if (caso.papel != null) {
            String email = caso.papel.toLowerCase() + "@teste.com";
            long id = criarConta(email, caso.papel);
            if (caso.rota.metodo != HttpMethod.POST) {
                criarPerfil(id);
            }
            token = tokenDe(email);
        }

        var resposta = chamar(caso.rota.metodo, caso.rota.caminho, token, caso.rota.corpo);
        resposta.andExpect(caso.esperado >= 400 ? erro(caso.esperado) : status().is(caso.esperado));
    }

    @Test
    void matrizCobreTodasAsRotasDaAplicacao() {
        Set<String> declaradas = new TreeSet<>();
        mapeamentos.getHandlerMethods().forEach((info, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("com.astrovoluntario")) {
                info.getMethodsCondition().getMethods().forEach(m ->
                        info.getPatternValues().forEach(p -> declaradas.add(m + " " + p)));
            }
        });
        Set<String> cobertas = MATRIZ.stream().map(r -> r.metodo + " " + r.caminho).collect(Collectors.toSet());

        assertThat(declaradas).isNotEmpty();
        assertThat(cobertas).containsAll(declaradas);
    }

    @Test
    void semPermissaoComCorpoInvalidoContinuaSendo403() throws Exception {
        criarConta("voluntario@teste.com", "VOLUNTARIO");

        post("/users", tokenDe("voluntario@teste.com"), "{}").andExpect(erro(403));
        post("/users/register/admin", tokenDe("voluntario@teste.com"), "{malformado").andExpect(erro(403));
    }

    private void criarPerfil(long userId) {
        Long id = jdbc.queryForObject("INSERT INTO voluntarios (user_id, cidade) VALUES (?, 'Campina Grande') RETURNING id",
                Long.class, userId);
        jdbc.update("INSERT INTO voluntario_habilidades VALUES (?, 1)", id);
        jdbc.update("INSERT INTO voluntario_causas VALUES (?, 1)", id);
    }
}
