package sn.syscad.dossiers.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {
  public static final String HEADER_NAME = "X-Request-Id";
  public static final String ATTRIBUTE_NAME = RequestIdFilter.class.getName() + ".requestId";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String requestId = request.getHeader(HEADER_NAME);
    if (requestId == null
        || requestId.isBlank()
        || requestId.length() > 200
        || !requestId.matches("[A-Za-z0-9._:-]+")) {
      requestId = UUID.randomUUID().toString();
    }

    String previousRequestId = MDC.get("requestId");
    request.setAttribute(ATTRIBUTE_NAME, requestId);
    response.setHeader(HEADER_NAME, requestId);
    MDC.put("requestId", requestId);
    try {
      filterChain.doFilter(request, response);
    } finally {
      response.setHeader(HEADER_NAME, requestId);
      if (previousRequestId == null) {
        MDC.remove("requestId");
      } else {
        MDC.put("requestId", previousRequestId);
      }
    }
  }
}
