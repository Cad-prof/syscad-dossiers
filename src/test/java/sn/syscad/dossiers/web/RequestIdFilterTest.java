package sn.syscad.dossiers.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  @Test
  void preservesIncomingRequestId() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(RequestIdFilter.HEADER_NAME, "client-trace-42");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertThat(response.getHeader(RequestIdFilter.HEADER_NAME)).isEqualTo("client-trace-42");
    assertThat(request.getAttribute(RequestIdFilter.ATTRIBUTE_NAME)).isEqualTo("client-trace-42");
    verify(chain).doFilter(request, response);
  }

  @Test
  void generatesRequestIdWhenMissing() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, mock(FilterChain.class));

    assertThat(response.getHeader(RequestIdFilter.HEADER_NAME)).isNotBlank();
    assertThat(response.getHeader(RequestIdFilter.HEADER_NAME))
        .isEqualTo(request.getAttribute(RequestIdFilter.ATTRIBUTE_NAME));
  }
}
