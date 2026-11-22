package sn.syscad.dossiers.api;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import sn.syscad.dossiers.application.DossierService;
import sn.syscad.dossiers.application.DossierService.ResultatDossier;
import sn.syscad.dossiers.domain.StatutParcelle;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.web.ApiException;
import sn.syscad.dossiers.web.RequestIdFilter;

@RestController
public class DossierController {
  private final DossierService service;

  public DossierController(DossierService service) {
    this.service = service;
  }

  @GetMapping("/api/v1/parcelles/{parcelleId}/dossier")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'AUTORITE_VALIDATION')")
  public ResponseEntity<DossierResponse> consulter(
      @PathVariable UUID parcelleId, @AuthenticationPrincipal UserIdentity identity) {
    DossierResponse dossier = service.consulter(parcelleId, identity, requestId());
    return ResponseEntity.ok().eTag(etag(dossier.meta().versionId())).body(dossier);
  }

  @PutMapping("/api/v1/parcelles/{parcelleId}/dossier")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS')")
  public ResponseEntity<DossierResponse> enregistrer(
      @PathVariable UUID parcelleId,
      @Valid @RequestBody PutDossierRequest request,
      @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
      @AuthenticationPrincipal UserIdentity identity) {
    ResultatDossier resultat =
        service.enregistrer(parcelleId, request, parseIfMatch(ifMatch), identity, requestId());
    DossierResponse body =
        service.reponse(resultat.dossier(), identity.role(), null, java.util.List.of());
    if (resultat.cree()) {
      return ResponseEntity.created(URI.create("/api/v1/parcelles/" + parcelleId + "/dossier"))
          .eTag(etag(resultat.dossier().versionId()))
          .body(body);
    }
    return ResponseEntity.ok().eTag(etag(resultat.dossier().versionId())).body(body);
  }

  @GetMapping("/api/v1/parcelles/{parcelleId}/dossier/historique")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'AUTORITE_VALIDATION')")
  public PageResponse<VersionDossierResponse> historique(
      @PathVariable UUID parcelleId,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int taille,
      @AuthenticationPrincipal UserIdentity identity) {
    verifierPagination(page, taille);
    return service.historique(parcelleId, page, taille, identity, requestId());
  }

  @PostMapping("/api/v1/parcelles/{parcelleId}/dossier/statuts")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS')")
  public ResponseEntity<StatutResponse> ajouterStatut(
      @PathVariable UUID parcelleId,
      @Valid @RequestBody StatutRequest request,
      @AuthenticationPrincipal UserIdentity identity) {
    StatutParcelle statut = service.ajouterStatut(parcelleId, request, identity, requestId());
    return ResponseEntity.status(HttpStatus.CREATED)
        .eTag(etag(statut.versionId()))
        .body(
            new StatutResponse(
                statut.id(),
                statut.categorie(),
                statut.libelle(),
                statut.dateEffet(),
                statut.source(),
                statut.reference(),
                statut.versionId(),
                statut.creeLe(),
                statut.creePar()));
  }

  private String requestId() {
    var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
    Object requestId = attributes.getRequest().getAttribute(RequestIdFilter.ATTRIBUTE_NAME);
    return requestId == null ? "" : requestId.toString();
  }

  private Integer parseIfMatch(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String version = value.trim().replaceFirst("^W/", "");
    if (version.length() < 3
        || version.charAt(0) != '"'
        || version.charAt(version.length() - 1) != '"') {
      throw new ApiException(
          HttpStatus.PRECONDITION_FAILED, "VERSION_OBSOLETE", "La valeur If-Match est invalide.");
    }
    try {
      return Integer.valueOf(version.substring(1, version.length() - 1));
    } catch (NumberFormatException exception) {
      throw new ApiException(
          HttpStatus.PRECONDITION_FAILED, "VERSION_OBSOLETE", "La valeur If-Match est invalide.");
    }
  }

  private void verifierPagination(int page, int taille) {
    if (page < 1 || taille < 1 || taille > 100) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "PARAMETRE_INVALIDE",
          "page doit être supérieur à 0 et taille comprise entre 1 et 100.");
    }
  }

  private String etag(int versionId) {
    return "W/\"" + versionId + "\"";
  }
}
