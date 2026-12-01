package sn.syscad.dossiers.api;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import sn.syscad.dossiers.application.DepotDemande;
import sn.syscad.dossiers.application.DepotDossier;
import sn.syscad.dossiers.application.DepotPieces;
import sn.syscad.dossiers.application.JournalOperations;
import sn.syscad.dossiers.application.StockagePieces;
import sn.syscad.dossiers.domain.Piece;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.web.ApiException;

@Service
public class PieceService {
  private static final Logger LOGGER = LoggerFactory.getLogger(PieceService.class);
  private static final int TAILLE_MAX = 5 * 1024 * 1024;
  private final DepotDossier depotDossier;
  private final DepotDemande depotDemande;
  private final DepotPieces depotPieces;
  private final StockagePieces stockage;
  private final JournalOperations journal;

  public PieceService(
      DepotDossier depotDossier,
      DepotDemande depotDemande,
      DepotPieces depotPieces,
      StockagePieces stockage,
      JournalOperations journal) {
    this.depotDossier = depotDossier;
    this.depotDemande = depotDemande;
    this.depotPieces = depotPieces;
    this.stockage = stockage;
    this.journal = journal;
  }

  @Transactional
  public Piece televerser(
      UUID parcelleId,
      MultipartFile fichier,
      String type,
      String description,
      UUID demandeId,
      UserIdentity identity,
      String requestId) {
    var dossier =
        depotDossier
            .trouverParParcelle(parcelleId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND,
                        "DOSSIER_INTROUVABLE",
                        "Aucun dossier n'existe pour cette parcelle."));
    verifierType(type);
    if (description != null && description.length() > 500) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "DESCRIPTION_PIECE_INVALIDE",
          "La description ne peut dépasser 500 caractères.");
    }
    byte[] contenu = lireContenu(fichier);
    String typeMime = detecterType(contenu);
    String nomOriginal = nomOriginal(fichier.getOriginalFilename());
    UUID id = UUID.randomUUID();
    Instant maintenant = Instant.now();
    Piece piece =
        new Piece(
            id,
            dossier.id(),
            demandeId,
            nomOriginal,
            typeMime,
            contenu.length,
            sha256(contenu),
            type,
            description,
            maintenant,
            identity.userId());
    if (demandeId != null && depotDemande.trouver(demandeId, parcelleId).isEmpty()) {
      throw new ApiException(
          HttpStatus.NOT_FOUND, "DEMANDE_INTROUVABLE", "La demande associée est introuvable.");
    }

    try {
      stockage.enregistrer(id, typeMime, contenu);
    } catch (IOException exception) {
      throw new IllegalStateException("Impossible de stocker la pièce.", exception);
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) {
              try {
                stockage.supprimer(id, typeMime);
              } catch (IOException exception) {
                LOGGER.error(
                    "Échec du nettoyage d'une pièce après annulation de transaction.", exception);
              }
            }
          }
        });
    depotPieces.enregistrer(piece);
    journal.enregistrer(
        identity, "DEPOT_PIECE", "DOSSIER", dossier.id().toString(), type, requestId);
    return piece;
  }

  @Transactional
  public DownloadPiece telecharger(
      UUID parcelleId, UUID pieceId, UserIdentity identity, String requestId) {
    var dossier =
        depotDossier
            .trouverParParcelle(parcelleId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND,
                        "DOSSIER_INTROUVABLE",
                        "Aucun dossier n'existe pour cette parcelle."));
    Piece piece =
        depotPieces
            .trouver(dossier.id(), pieceId)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.NOT_FOUND, "PIECE_INTROUVABLE", "La pièce est introuvable."));
    journal.enregistrer(
        identity, "CONSULTATION_PIECE", "PIECE", piece.id().toString(), null, requestId);
    try {
      return new DownloadPiece(piece, stockage.lire(piece.id(), piece.typeMime()));
    } catch (IOException exception) {
      throw new IllegalStateException("Impossible de lire la pièce stockée.", exception);
    }
  }

  private byte[] lireContenu(MultipartFile fichier) {
    if (fichier == null || fichier.isEmpty()) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "FICHIER_REQUIS", "Un fichier non vide est requis.");
    }
    if (fichier.getSize() > TAILLE_MAX) {
      throw new ApiException(
          HttpStatus.PAYLOAD_TOO_LARGE,
          "FICHIER_TROP_VOLUMINEUX",
          "La taille maximale est de 5 Mo.");
    }
    try {
      return fichier.getBytes();
    } catch (IOException exception) {
      throw new IllegalStateException("Impossible de lire le fichier transmis.", exception);
    }
  }

  private String detecterType(byte[] contenu) {
    if (commencePar(contenu, new byte[] {'%', 'P', 'D', 'F', '-'})) {
      return "application/pdf";
    }
    if (commencePar(contenu, new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a})) {
      return "image/png";
    }
    if (commencePar(contenu, new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff})) {
      return "image/jpeg";
    }
    throw new ApiException(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "FORMAT_PIECE_NON_SUPPORTE",
        "Seuls les contenus PDF, PNG et JPEG sont acceptés.");
  }

  private boolean commencePar(byte[] contenu, byte[] signature) {
    if (contenu.length < signature.length) {
      return false;
    }
    for (int index = 0; index < signature.length; index++) {
      if (contenu[index] != signature[index]) {
        return false;
      }
    }
    return true;
  }

  private void verifierType(String type) {
    if (type == null
        || !java.util.List.of("TITRE", "PLAN", "COURRIER", "EXTRAIT_PLAN", "AUTRE")
            .contains(type)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "TYPE_PIECE_INVALIDE", "Le type de pièce est inconnu.");
    }
  }

  private String nomOriginal(String nom) {
    if (nom == null || nom.isBlank()) {
      return "fichier";
    }
    String simple = nom.replace('\\', '/');
    int separator = simple.lastIndexOf('/');
    String base = separator >= 0 ? simple.substring(separator + 1) : simple;
    int start =
        base.offsetByCodePoints(0, Math.max(0, base.codePointCount(0, base.length()) - 255));
    return base.substring(start);
  }

  private String sha256(byte[] contenu) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 n'est pas disponible.", exception);
    }
  }

  public PieceResponse reponse(Piece piece) {
    return new PieceResponse(
        piece.id(),
        piece.nomOriginal(),
        piece.typeMime(),
        piece.taille(),
        piece.sha256(),
        piece.type(),
        piece.description(),
        piece.deposeLe(),
        piece.deposePar());
  }

  public record DownloadPiece(Piece piece, byte[] contenu) {}
}
