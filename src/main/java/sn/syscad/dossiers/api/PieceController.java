package sn.syscad.dossiers.api;

import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import sn.syscad.dossiers.api.PieceService.DownloadPiece;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.web.RequestIdFilter;

@RestController
public class PieceController {
  private final PieceService service;

  public PieceController(PieceService service) {
    this.service = service;
  }

  @PostMapping(
      path = "/api/v1/parcelles/{parcelleId}/dossier/pieces",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS')")
  public ResponseEntity<PieceResponse> televerser(
      @PathVariable UUID parcelleId,
      @RequestParam("fichier") MultipartFile fichier,
      @RequestParam String type,
      @RequestParam(required = false) String description,
      @RequestParam(required = false) UUID demandeId,
      @AuthenticationPrincipal UserIdentity identity) {
    var piece =
        service.televerser(
            parcelleId, fichier, type, description, demandeId, identity, requestId());
    return ResponseEntity.created(
            java.net.URI.create(
                "/api/v1/parcelles/" + parcelleId + "/dossier/pieces/" + piece.id()))
        .body(service.reponse(piece));
  }

  @GetMapping("/api/v1/parcelles/{parcelleId}/dossier/pieces/{pieceId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE_DOSSIERS', 'AUTORITE_VALIDATION')")
  public ResponseEntity<ByteArrayResource> telecharger(
      @PathVariable UUID parcelleId,
      @PathVariable UUID pieceId,
      @AuthenticationPrincipal UserIdentity identity) {
    DownloadPiece telechargement = service.telecharger(parcelleId, pieceId, identity, requestId());
    String extension =
        switch (telechargement.piece().typeMime()) {
          case "application/pdf" -> ".pdf";
          case "image/png" -> ".png";
          case "image/jpeg" -> ".jpg";
          default -> throw new IllegalStateException("Type MIME de pièce non supporté.");
        };
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(telechargement.piece().typeMime()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename("piece-" + pieceId + extension)
                .build()
                .toString())
        .header("X-Content-Type-Options", "nosniff")
        .body(new ByteArrayResource(telechargement.contenu()));
  }

  private String requestId() {
    var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
    Object requestId = attributes.getRequest().getAttribute(RequestIdFilter.ATTRIBUTE_NAME);
    return requestId == null ? "" : requestId.toString();
  }
}
