package sn.syscad.dossiers.traitement;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class TraitementClientConfiguration {
  @Bean
  CatalogueParcelles catalogueParcelles(TraitementClientProperties properties) {
    HttpClient httpClient =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(properties.connectTimeoutMs()))
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));

    RestClient restClient =
        RestClient.builder()
            .baseUrl(properties.baseUrl())
            .defaultHeaders(
                headers -> {
                  headers.set("X-User-Id", properties.serviceUserId());
                  headers.set("X-User-Role", properties.serviceRole());
                })
            .requestFactory(requestFactory)
            .build();
    return new RestCatalogueParcelles(restClient);
  }
}
