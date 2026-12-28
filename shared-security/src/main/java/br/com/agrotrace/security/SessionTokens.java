package br.com.agrotrace.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.util.WebUtils;

/**
 * Emite e lê a sessão, um JWT assinado em um cookie HttpOnly. Cada serviço a valida sozinho, sem consultar os outros.
 * O prazo é curto porque um token emitido não pode ser cancelado: a conta só é conferida de novo na renovação.
 */
public class SessionTokens {

    public static final String COOKIE = "agrotrace_session";
    static final Duration LIFETIME = Duration.ofMinutes(15);
    static final String ROLE = "role";
    private static final String AUTHENTICATED_AT = "auth_time";
    private static final String ISSUER = "agrotrace";
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final boolean secureCookie;
    private final Clock clock;

    public SessionTokens(AuthProperties properties, Clock clock) {
        byte[] secret = properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("AUTH_SECRET deve ter pelo menos " + MIN_SECRET_BYTES + " caracteres");
        }
        SecretKey key = new SecretKeySpec(secret, "HmacSHA256");
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        jwtDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = jwtDecoder;
        this.secureCookie = properties.secureCookie();
        this.clock = clock;
    }

    /** @param authenticatedAt quando a senha foi conferida; não muda nas renovações */
    public ResponseCookie issue(String username, String role, Instant authenticatedAt) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(ISSUER).subject(username).claim(ROLE, role)
                .claim(AUTHENTICATED_AT, authenticatedAt.getEpochSecond())
                .issuedAt(now).expiresAt(now.plus(LIFETIME)).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return cookie(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), LIFETIME);
    }

    public ResponseCookie clear() {
        return cookie("", Duration.ZERO);
    }

    public Optional<Jwt> read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        if (cookie == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(decoder.decode(cookie.getValue()));
        } catch (JwtException e) {
            return Optional.empty();
        }
    }

    public static Instant authenticatedAt(Jwt session) {
        return Instant.ofEpochSecond(((Number) session.getClaim(AUTHENTICATED_AT)).longValue());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api")
                .maxAge(maxAge).build();
    }
}
