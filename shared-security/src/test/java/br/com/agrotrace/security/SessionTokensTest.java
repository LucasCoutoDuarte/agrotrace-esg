package br.com.agrotrace.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;

class SessionTokensTest {

    private static final Clock CLOCK = Clock.systemUTC();
    private static final Instant LOGIN = Instant.parse("2026-02-10T12:00:00Z");

    private final SessionTokens tokens = tokens("segredo-de-teste-com-32-caracteres", CLOCK);

    @Test
    void readsTheSessionItIssued() {
        ResponseCookie cookie = tokens.issue("ana", "OPERATOR", LOGIN);

        Jwt session = read(cookie.getValue()).orElseThrow();

        assertThat(session.getSubject()).isEqualTo("ana");
        assertThat(SessionTokens.authenticatedAt(session)).isEqualTo(LOGIN);
        assertThat(cookie.toString()).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api");
    }

    @Test
    void rejectsExpiredForgedAndUnsignedSessions() {
        Clock past = Clock.offset(CLOCK, Duration.ofHours(-1));
        String valid = tokens.issue("ana", "OPERATOR", LOGIN).getValue();
        String claims = valid.split("\\.")[1];
        String asAdmin = base64(new String(Base64.getUrlDecoder().decode(claims), StandardCharsets.UTF_8)
                .replace("OPERATOR", "ADMIN"));

        assertThat(read(tokens("segredo-de-teste-com-32-caracteres", past).issue("ana", "ADMIN", LOGIN).getValue()))
                .isEmpty();
        assertThat(read(tokens("outro-segredo-que-tem-32-caracteres", CLOCK).issue("ana", "ADMIN", LOGIN).getValue()))
                .isEmpty();
        assertThat(read(valid.replace(claims, asAdmin))).isEmpty();
        assertThat(read(base64("{\"alg\":\"none\"}") + "." + asAdmin + ".")).isEmpty();
        assertThat(read("")).isEmpty();
    }

    @Test
    void refusesAShortSecret() {
        assertThatThrownBy(() -> tokens("curto", CLOCK)).hasMessageContaining("AUTH_SECRET");
    }

    private static SessionTokens tokens(String secret, Clock clock) {
        return new SessionTokens(new AuthProperties(secret, true), clock);
    }

    private Optional<Jwt> read(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(SessionTokens.COOKIE, value));
        return tokens.read(request);
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
