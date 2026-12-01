package sn.syscad.dossiers.traitement;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.client.RestClient;

@Configuration
public class TraitementClientConfiguration {
  @Bean
  OAuth2AuthorizedClientManager traitementAuthorizedClientManager(
      ClientRegistrationRepository registrations) {
    OAuth2AuthorizedClientService authorizedClients =
        new InMemoryOAuth2AuthorizedClientService(registrations);
    AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
        new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
    manager.setAuthorizedClientProvider(
        OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build());
    return manager;
  }

  @Bean
  CatalogueParcelles catalogueParcelles(
      TraitementClientProperties properties, OAuth2AuthorizedClientManager manager) {
    HttpClient httpClient =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(properties.connectTimeoutMs()))
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));

    ClientHttpRequestInterceptor bearerTokenInterceptor =
        (request, body, execution) -> {
          var authorizedClient =
              manager.authorize(
                  OAuth2AuthorizeRequest.withClientRegistrationId("traitement-service")
                      .principal("syscad-dossiers")
                      .build());
          if (authorizedClient == null) {
            throw new IllegalStateException(
                "OAuth2 client credentials could not obtain a Traitement access token.");
          }
          request.getHeaders().setBearerAuth(authorizedClient.getAccessToken().getTokenValue());
          return execution.execute(request, body);
        };
    RestClient restClient =
        RestClient.builder()
            .baseUrl(properties.baseUrl())
            .requestFactory(requestFactory)
            .requestInterceptor(bearerTokenInterceptor)
            .build();
    return new RestCatalogueParcelles(restClient);
  }
}
