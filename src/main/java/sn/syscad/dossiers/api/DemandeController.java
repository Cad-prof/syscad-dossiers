package sn.syscad.dossiers.api;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import sn.syscad.dossiers.application.DemandeService;
import sn.syscad.dossiers.domain.Demande;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.web.ApiException;
import sn.syscad.dossiers.web.RequestIdFilter;

@RestController
public class DemandeController {
  private final DemandeService service;

  public DemandeController(DemandeService service) {
    this.service = service;
  }

  @PostMapping("/api/v1/parcelles/{parcelleId}/demandes/extrait-plan")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'UTILISATEUR_AUTORISE')")
  public ResponseEntity<DemandeResponse> deposerExtrait(
      @PathVariable UUID parcelleId,
      @Valid @RequestBody DemandeExtraitRequest request,
      @AuthenticationPrincipal UserIdentity identity) {
    Demande demande = service.deposerExtrait(parcelleId, request, identity, requestId());
    return ResponseEntity.created(
            URI.create("/api/v1/parcelles/" + parcelleId + "/demandes/" + demande.id()))
        .eTag(etag(demande.versionId()))
        .body(service.reponse(demande));
  }

  @PostMapping("/api/v1/parcelles/{parcelleId}/demandes/reattribution")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS')")
  public ResponseEntity<DemandeResponse> deposerReattribution(
      @PathVariable UUID parcelleId,
      @Valid @RequestBody DemandeReattributionRequest request,
      @AuthenticationPrincipal UserIdentity identity) {
    Demande demande = service.deposerReattribution(parcelleId, request, identity, requestId());
    return ResponseEntity.created(
            URI.create("/api/v1/parcelles/" + parcelleId + "/demandes/" + demande.id()))
        .eTag(etag(demande.versionId()))
        .body(service.reponse(demande));
  }

  @GetMapping("/api/v1/parcelles/{parcelleId}/demandes")
  @PreAuthorize(
      "hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'AUTORITE_VALIDATION', 'UTILISATEUR_AUTORISE')")
  public PageResponse<DemandeResumeResponse> lister(
      @PathVariable UUID parcelleId,
      @RequestParam(required = false) String type,
      @RequestParam(required = false) String etat,
      @RequestParam(required = false) LocalDate depuis,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int taille,
      @AuthenticationPrincipal UserIdentity identity) {
    verifierPagination(page, taille);
    return service.lister(parcelleId, type, etat, depuis, page, taille, identity, requestId());
  }

  @GetMapping("/api/v1/parcelles/{parcelleId}/demandes/{demandeId}")
  @PreAuthorize(
      "hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'AUTORITE_VALIDATION', 'UTILISATEUR_AUTORISE')")
  public ResponseEntity<DemandeResponse> suivre(
      @PathVariable UUID parcelleId,
      @PathVariable UUID demandeId,
      @AuthenticationPrincipal UserIdentity identity) {
    Demande demande = service.suivre(parcelleId, demandeId, identity);
    return ResponseEntity.ok().eTag(etag(demande.versionId())).body(service.reponse(demande));
  }

  @PostMapping("/api/v1/parcelles/{parcelleId}/demandes/{demandeId}/transitions")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS')")
  public ResponseEntity<DemandeResponse> transitionner(
      @PathVariable UUID parcelleId,
      @PathVariable UUID demandeId,
      @Valid @RequestBody TransitionRequest request,
      @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
      @AuthenticationPrincipal UserIdentity identity) {
    Demande demande =
        service.transitionner(
            parcelleId, demandeId, request, parseIfMatch(ifMatch), identity, requestId());
    return ResponseEntity.ok().eTag(etag(demande.versionId())).body(service.reponse(demande));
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
      return -1;
    }
    try {
      return Integer.valueOf(version.substring(1, version.length() - 1));
    } catch (NumberFormatException exception) {
      return -1;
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
