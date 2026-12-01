package sn.syscad.dossiers.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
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
    var currentAuthentication = SecurityContextHolder.getContext().getAuthentication();
    if (!(currentAuthentication instanceof JwtAuthenticationToken jwtAuthentication)) {
      filterChain.doFilter(request, response);
      return;
    }

    String userId = jwtAuthentication.getToken().getSubject();
    if (userId == null || userId.isBlank() || userId.length() > 200) {
      problemResponseWriter.write(
          response,
          HttpStatus.UNAUTHORIZED,
          "Unauthorized",
          "Le jeton ne contient pas de sujet utilisateur valide.",
          "SUJET_INVALIDE");
      return;
    }

    Object realmAccess = jwtAuthentication.getToken().getClaims().get("realm_access");
    Object rawRoles = realmAccess instanceof Map<?, ?> claims ? claims.get("roles") : null;
    Set<UserRole> roles =
        rawRoles instanceof Collection<?> claims
            ? claims.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(UserRole::fromClaim)
                .flatMap(java.util.Optional::stream)
                .collect(java.util.stream.Collectors.toUnmodifiableSet())
            : Set.of();
    if (roles.isEmpty()) {
      problemResponseWriter.write(
          response,
          HttpStatus.FORBIDDEN,
          "Forbidden",
          "Le jeton ne contient aucun rôle SysCad reconnu.",
          "ROLE_INCONNU");
      return;
    }

    UserIdentity identity = new UserIdentity(userId, roles);
    var identityAuthentication =
        UsernamePasswordAuthenticationToken.authenticated(
            identity,
            jwtAuthentication.getToken(),
            roles.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList());
    identityAuthentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
    SecurityContextHolder.getContext().setAuthentication(identityAuthentication);
    filterChain.doFilter(request, response);
  }
}
