package br.com.agrotrace.traceability.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestBodyLimitFilterTest {

    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @Test
    void passesBodyAtTheLimitUnchanged() throws Exception {
        byte[] body = new byte[RequestBodyLimitFilter.MAX_BYTES];
        body[0] = 1;

        new RequestBodyLimitFilter().doFilter(request(body), response, chain);

        assertThat(chain.getRequest().getInputStream().readAllBytes()).isEqualTo(body);
    }

    @Test
    void rejectsLargerBodyBeforeItReachesTheApplication() throws Exception {
        new RequestBodyLimitFilter().doFilter(request(new byte[RequestBodyLimitFilter.MAX_BYTES + 1]), response, chain);

        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(chain.getRequest()).isNull();
    }

    private static MockHttpServletRequest request(byte[] body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/");
        request.setContent(body);
        return request;
    }
}
