package sn.syscad.dossiers.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class IdentityFilter extends OncePerRequestFilter {
  private final ProblemResponseWriter problemResponseWriter;

  public IdentityFilter(ProblemResponseWriter problemResponseWriter) {
    this.problemResponseWriter = problemResponseWriter;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getServletPath();
    return path.equals("/actuator/health")
        || path.startsWith("/actuator/health/")
        || path.equals("/actuator/info")
        || path.startsWith("/v3/api-docs")
        || path.startsWith("/swagger-ui");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String userId = request.getHeader("X-User-Id");
    String roleHeader = request.getHeader("X-User-Role");
    if (userId == null
        || userId.isBlank()
        || userId.length() > 200
        || roleHeader == null
        || roleHeader.isBlank()) {
      problemResponseWriter.write(
          response,
          HttpStatus.UNAUTHORIZED,
          "Unauthorized",
          "Les en-têtes d'identité sont requis.",
          "NON_AUTHENTIFIE");
      return;
    }

    var role = UserRole.fromHeader(roleHeader);
    if (role.isEmpty()) {
      problemResponseWriter.write(
          response,
          HttpStatus.FORBIDDEN,
          "Forbidden",
          "Le rôle fourni est inconnu.",
          "ROLE_INCONNU");
      return;
    }

    UserIdentity identity = new UserIdentity(userId, role.get());
    var authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            identity, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.get().name())));
    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
    SecurityContextHolder.getContext().setAuthentication(authentication);
    filterChain.doFilter(request, response);
  }
}
