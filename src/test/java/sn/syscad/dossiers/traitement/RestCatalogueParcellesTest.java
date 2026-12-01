package sn.syscad.dossiers.traitement;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import sn.syscad.dossiers.web.ApiException;

class RestCatalogueParcellesTest {
  private final WireMockServer wireMock =
      new WireMockServer(WireMockConfiguration.options().dynamicPort());
  private CatalogueParcelles catalogue;

  @BeforeEach
  void startServer() {
    wireMock.start();
    var factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    factory.setReadTimeout(Duration.ofSeconds(5));
    RestClient client =
        RestClient.builder()
            .baseUrl("http://localhost:" + wireMock.port())
            .defaultHeader("X-User-Id", "syscad-dossiers")
            .defaultHeader("X-User-Role", "UTILISATEUR_AUTORISE")
            .requestFactory(factory)
            .build();
    catalogue = new RestCatalogueParcelles(client);
  }

  @AfterEach
  void stopServer() {
    wireMock.stop();
  }

  @Test
  void getsMinimalParcelFieldsAndForwardsServiceIdentityAndRequestId() {
    UUID id = UUID.fromString("1b671a64-40d5-491e-99b0-da01ff1f3341");
    wireMock.stubFor(
        get(urlEqualTo("/api/v1/parcelles/" + id))
            .willReturn(
                okJson(
                    """
                    {"id":"1b671a64-40d5-491e-99b0-da01ff1f3341",
                     "referenceCadastrale":"REF-FACTICE-01",
                     "commune":"Commune factice","geometrie":{"type":"Polygon"}}
                    """)));

    var fiche = catalogue.obtenirFiche(id, "request-123");

    assertThat(fiche.referenceCadastrale()).isEqualTo("REF-FACTICE-01");
    wireMock.verify(
        getRequestedFor(urlEqualTo("/api/v1/parcelles/" + id))
            .withHeader("X-User-Id", equalTo("syscad-dossiers"))
            .withHeader("X-User-Role", equalTo("UTILISATEUR_AUTORISE"))
            .withHeader("X-Request-Id", equalTo("request-123")));
  }

  @Test
  void mapsMissingParcelToStableNotFoundError() {
    UUID id = UUID.fromString("1b671a64-40d5-491e-99b0-da01ff1f3341");
    wireMock.stubFor(get(urlEqualTo("/api/v1/parcelles/" + id)).willReturn(notFound()));

    assertThatThrownBy(() -> catalogue.obtenirFiche(id, "request-404"))
        .isInstanceOfSatisfying(
            ApiException.class,
            exception -> {
              assertThat(exception.status()).isEqualTo(HttpStatus.NOT_FOUND);
              assertThat(exception.code()).isEqualTo("PARCELLE_INTROUVABLE");
            });
  }

  @Test
  void mapsUpstreamServerErrorToServiceUnavailable() {
    wireMock.stubFor(
        get(urlPathEqualTo("/api/v1/parcelles"))
            .willReturn(serverError().withBody("corps non journalisé")));

    assertThatThrownBy(() -> catalogue.rechercher(null, null, 1, 20, "request-503"))
        .isInstanceOfSatisfying(
            ApiException.class,
            exception -> {
              assertThat(exception.status().value()).isEqualTo(503);
              assertThat(exception.code()).isEqualTo("SERVICE_TRAITEMENT_INDISPONIBLE");
              assertThat(exception.getMessage()).doesNotContain("corps non journalisé");
            });
  }

  @Test
  void searchesUsingSpecifiedQueryParameters() {
    wireMock.stubFor(
        get(urlPathEqualTo("/api/v1/parcelles"))
            .withQueryParam("commune", equalTo("Commune factice"))
            .withQueryParam("reference", equalTo("REF-01"))
            .withQueryParam("page", equalTo("2"))
            .withQueryParam("taille", equalTo("10"))
            .willReturn(
                okJson(
                    """
                    {"contenu":[{"id":"1b671a64-40d5-491e-99b0-da01ff1f3341",
                                 "referenceCadastrale":"REF-01",
                                 "commune":"Commune factice"}],
                     "page":2,"taille":10,"totalElements":1}
                    """)));

    var page = catalogue.rechercher("Commune factice", "REF-01", 2, 10, "request-search");

    assertThat(page.contenu()).hasSize(1);
    assertThat(page.contenu().get(0).referenceCadastrale()).isEqualTo("REF-01");
    assertThat(page.totalElements()).isEqualTo(1);
    wireMock.verify(
        getRequestedFor(urlPathEqualTo("/api/v1/parcelles"))
            .withHeader("X-Request-Id", equalTo("request-search")));
  }
}
