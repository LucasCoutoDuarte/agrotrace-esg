package br.com.agrotrace.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica a requisição pelo cookie de sessão. O filtro de bearer token do Spring Security não serve aqui: ele
 * dispensa a proteção contra CSRF, que é necessária quando o navegador envia a credencial sozinho.
 */
class SessionFilter extends OncePerRequestFilter {

    private final SessionTokens tokens;

    SessionFilter(SessionTokens tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        tokens.read(request).ifPresent(SessionFilter::authenticate);
        chain.doFilter(request, response);
    }

    private static void authenticate(Jwt session) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(session.getSubject(), null,
                AuthorityUtils.createAuthorityList("ROLE_" + session.getClaimAsString(SessionTokens.ROLE))));
        SecurityContextHolder.setContext(context);
    }
}
