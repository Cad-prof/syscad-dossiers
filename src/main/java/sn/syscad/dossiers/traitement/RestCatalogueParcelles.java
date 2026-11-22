package sn.syscad.dossiers.traitement;

import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import sn.syscad.dossiers.web.ApiException;
import sn.syscad.dossiers.web.RequestIdFilter;

public class RestCatalogueParcelles implements CatalogueParcelles {
  private final RestClient restClient;

  public RestCatalogueParcelles(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public FicheParcelle obtenirFiche(UUID parcelleId, String requestId) {
    try {
      return restClient
          .get()
          .uri("/api/v1/parcelles/{id}", parcelleId)
          .headers(headers -> headers.set(RequestIdFilter.HEADER_NAME, requestId))
          .retrieve()
          .onStatus(
              status -> status.value() == 404,
              (request, response) -> {
                throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "PARCELLE_INTROUVABLE",
                    "La parcelle demandée est introuvable dans syscad-traitement.");
              })
          .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> throwUnavailable())
          .body(FicheParcelle.class);
    } catch (ResourceAccessException exception) {
      throw unavailable();
    }
  }

  @Override
  public PageParcelles rechercher(
      String commune, String reference, int page, int taille, String requestId) {
    try {
      return restClient
          .get()
          .uri(
              uriBuilder ->
                  uriBuilder
                      .path("/api/v1/parcelles")
                      .queryParamIfPresent("commune", Optional.ofNullable(commune))
                      .queryParamIfPresent("reference", Optional.ofNullable(reference))
                      .queryParam("page", page)
                      .queryParam("taille", taille)
                      .build())
          .headers(headers -> headers.set(RequestIdFilter.HEADER_NAME, requestId))
          .retrieve()
          .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> throwUnavailable())
          .body(PageParcelles.class);
    } catch (ResourceAccessException exception) {
      throw unavailable();
    }
  }

  private static void throwUnavailable() {
    throw unavailable();
  }

  private static ApiException unavailable() {
    return new ApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        "SERVICE_TRAITEMENT_INDISPONIBLE",
        "Le service syscad-traitement est indisponible.");
  }
}
