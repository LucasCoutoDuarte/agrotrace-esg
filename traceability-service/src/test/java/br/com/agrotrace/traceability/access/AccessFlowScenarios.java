package br.com.agrotrace.traceability.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.agrotrace.security.SessionTokens;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Login real, com os cookies trocados como no navegador. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class AccessFlowScenarios {

    private static final String ADMIN_PASSWORD = "senha-de-teste-1";
    private static final String PASSWORD = "senha-da-operadora";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    @Autowired
    MockMvc mvc;
    @Autowired
    SessionTokens tokens;
    @Autowired
    Clock clock;

    private Cookie csrf;
    private Cookie admin;
    private String operator;

    @BeforeEach
    void createOperator() throws Exception {
        csrf = mvc.perform(get("/api/v1/session")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie(CSRF_COOKIE);
        admin = login("admin", ADMIN_PASSWORD);
        operator = "op-" + UUID.randomUUID();
        send(post("/api/v1/users"), admin, """
                {"username":"%s","password":"%s","role":"OPERATOR"}""".formatted(operator, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void nothingIsReadableWithoutLogin() throws Exception {
        for (String path : new String[] {"/api/v1/lots", "/api/v1/lots/" + UUID.randomUUID() + "/timeline",
                "/api/v1/users", "/api/v1/unknown"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Entre com seu usuário e senha"));
        }
    }

    @Test
    void theSessionOpensTheApiAndNamesTheAuthor() throws Exception {
        Cookie session = login(" " + operator.toUpperCase() + " ", PASSWORD);

        String location = send(post("/api/v1/lots"), session, """
                {"actorId":"admin","lot":{"propertyName":"Fazenda","carCode":"MT-5107925-A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1",
                 "crop":"Soja","season":"2025/2026"}}""").andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location).cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.events[0].actorId").value(operator));
        mvc.perform(get("/api/v1/session").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(operator));
    }

    @Test
    void writesNeedTheCsrfTokenEvenWithASession() throws Exception {
        String lot = "{\"lot\":{}}";
        MockHttpServletRequestBuilder forged = post("/api/v1/lots").cookie(admin, csrf)
                .contentType(MediaType.APPLICATION_JSON).content(lot);

        mvc.perform(forged).andExpect(status().isForbidden());
        mvc.perform(forged.header(CSRF_HEADER, "outro")).andExpect(status().isForbidden());
        send(post("/api/v1/lots"), admin, lot).andExpect(status().isBadRequest());
    }

    /** Trocar o token a cada resposta faria requisições simultâneas do painel receberem 403. */
    @Test
    void theCsrfTokenStaysTheSameAcrossRequests() throws Exception {
        mvc.perform(get("/api/v1/lots").cookie(admin, csrf)).andExpect(status().isOk())
                .andExpect(cookie().doesNotExist(CSRF_COOKIE));
    }

    @Test
    void sameAnswerForUnknownUserAndWrongPassword() throws Exception {
        tryLogin(operator, "errada").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuário ou senha incorretos"))
                .andExpect(cookie().doesNotExist(SessionTokens.COOKIE));
        tryLogin("nao-existe", "errada").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuário ou senha incorretos"));
    }

    @Test
    void repeatedFailuresBlockEvenTheRightPassword() throws Exception {
        for (String username : new String[] {operator, "inexistente-" + UUID.randomUUID().toString().substring(0, 8)}) {
            for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
                tryLogin(username, "errada").andExpect(status().isUnauthorized());
            }
            tryLogin(username, PASSWORD).andExpect(status().isTooManyRequests());
        }
    }

    @Test
    void onlyAdministratorsManageAccounts() throws Exception {
        Cookie session = login(operator, PASSWORD);

        mvc.perform(get("/api/v1/users").cookie(session)).andExpect(status().isForbidden());
        send(put("/api/v1/users/admin/password"), session, "{\"password\":\"tomada-de-conta\"}")
                .andExpect(status().isForbidden());
        send(post("/api/v1/users"), session, """
                {"username":"invasor","password":"senha-do-invasor","role":"ADMIN"}""").andExpect(status().isForbidden());
    }

    @Test
    void repeatedUsernameDoesNotReplaceTheAccount() throws Exception {
        send(post("/api/v1/users"), admin, """
                {"username":"%s","password":"outra-senha-longa","role":"ADMIN"}""".formatted(operator))
                .andExpect(status().isConflict());

        login(operator, PASSWORD);
    }

    @Test
    void rejectsWeakPasswordsAndInvalidUsernames() throws Exception {
        for (String body : new String[] {
                "{\"username\":\"valido\",\"password\":\"curta\",\"role\":\"OPERATOR\"}",
                "{\"username\":\"Com Espaço\",\"password\":\"senha-bem-longa\",\"role\":\"OPERATOR\"}",
                "{\"username\":\"valido\",\"password\":\"" + "ã".repeat(40) + "\",\"role\":\"OPERATOR\"}",
                "{\"username\":\"valido\",\"password\":\"senha-bem-longa\"}"}) {
            send(post("/api/v1/users"), admin, body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void deactivationEndsTheSessionAndBlocksLogin() throws Exception {
        Cookie session = login(operator, PASSWORD);

        setActive(operator, false).andExpect(status().isOk());
        mvc.perform(get("/api/v1/session").cookie(session)).andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(SessionTokens.COOKIE, 0));
        tryLogin(operator, PASSWORD).andExpect(status().isUnauthorized());

        setActive(operator, true).andExpect(status().isOk());
        login(operator, PASSWORD);
        setActive("admin", false).andExpect(status().isUnprocessableEntity());
        setActive("nao-existe", false).andExpect(status().isNotFound());
    }

    @Test
    void newPasswordEndsOlderSessions() throws Exception {
        Instant oneHourAgo = clock.instant().minusSeconds(3600);
        Cookie older = new Cookie(SessionTokens.COOKIE, tokens.issue(operator, "OPERATOR", oneHourAgo).getValue());
        Cookie session = login(operator, PASSWORD);

        send(put("/api/v1/session/password"), session, """
                {"currentPassword":"errada","newPassword":"nova-senha-longa"}""")
                .andExpect(status().isUnprocessableEntity());
        send(put("/api/v1/session/password"), session, """
                {"currentPassword":"%s","newPassword":"nova-senha-longa"}""".formatted(PASSWORD))
                .andExpect(status().isOk()).andExpect(cookie().exists(SessionTokens.COOKIE));

        mvc.perform(get("/api/v1/session").cookie(older)).andExpect(status().isNoContent());
        tryLogin(operator, PASSWORD).andExpect(status().isUnauthorized());
        login(operator, "nova-senha-longa");

        send(put("/api/v1/users/" + operator + "/password"), admin, "{\"password\":\"redefinida-pelo-admin\"}")
                .andExpect(status().isOk());
        login(operator, "redefinida-pelo-admin");
    }

    @Test
    void sessionIsNotRenewedForever() throws Exception {
        Instant yesterday = clock.instant().minus(AccountService.MAX_SESSION).minusSeconds(1);
        Cookie old = new Cookie(SessionTokens.COOKIE, tokens.issue("admin", "ADMIN", yesterday).getValue());

        mvc.perform(get("/api/v1/session").cookie(old)).andExpect(status().isNoContent());
    }

    @Test
    void logoutClearsTheCookie() throws Exception {
        send(delete("/api/v1/session"), admin, "").andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(SessionTokens.COOKIE, 0));
    }

    private Cookie login(String username, String password) throws Exception {
        Cookie session = tryLogin(username, password).andExpect(status().isOk())
                .andReturn().getResponse().getCookie(SessionTokens.COOKIE);
        assertThat(session.isHttpOnly()).isTrue();
        assertThat(session.getSecure()).isTrue();
        return session;
    }

    private ResultActions tryLogin(String username, String password) throws Exception {
        return send(post("/api/v1/session"), csrf, """
                {"username":"%s","password":"%s"}""".formatted(username, password));
    }

    private ResultActions setActive(String username, boolean active) throws Exception {
        return send(put("/api/v1/users/" + username + "/active"), admin, "{\"active\":" + active + "}");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Cookie session, String body) throws Exception {
        return mvc.perform(request.cookie(session, csrf).header(CSRF_HEADER, csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
