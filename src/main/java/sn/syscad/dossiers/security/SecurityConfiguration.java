package sn.syscad.dossiers.security;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {
  @Bean
  UserDetailsService disabledPasswordAuthentication() {
    return username -> {
      throw new UsernameNotFoundException("L'authentification par mot de passe n'est pas activée.");
    };
  }

  @Bean
  FilterRegistrationBean<IdentityFilter> identityFilterRegistration(IdentityFilter identityFilter) {
    FilterRegistrationBean<IdentityFilter> registration =
        new FilterRegistrationBean<>(identityFilter);
    registration.setEnabled(false);
    return registration;
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, IdentityFilter identityFilter, ProblemResponseWriter problemResponseWriter)
      throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(
                        "/actuator/health",
                        "/actuator/health/**",
                        "/actuator/info",
                        "/v3/api-docs",
                        "/v3/api-docs.yaml",
                        "/v3/api-docs/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            exceptions ->
                exceptions.accessDeniedHandler(
                    (request, response, exception) ->
                        problemResponseWriter.write(
                            response,
                            org.springframework.http.HttpStatus.FORBIDDEN,
                            "Forbidden",
                            "Le rôle fourni ne permet pas cette opération.",
                            "ROLE_INSUFFISANT")))
        .addFilterBefore(identityFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }
}
