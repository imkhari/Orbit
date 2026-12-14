package com.orbit.security;
import com.orbit.exception.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.web.servlet.HandlerExceptionResolver;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class AuthRateLimitFilterTest {
    @Test void changingSpoofedForwardedHeadersDoesNotBypassLimit() throws Exception {
        for (String path : new String[]{"forgot-password", "change-password"}) {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        var limiter = new AuthRateLimitFilter(resolver, true);
        for (int i=0; i<11; i++) {
            var request = new MockHttpServletRequest("POST", "/api/v1/auth/" + path);
            request.setRemoteAddr("192.0.2.1"); request.addHeader("X-Forwarded-For", "192.0.2." + (10+i));
            limiter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        }
        verify(resolver, times(1)).resolveException(any(), any(), isNull(), isA(TooManyRequestsException.class));
        }
    }
}
