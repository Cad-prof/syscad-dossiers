package sn.syscad.dossiers.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.syscad.dossiers.api.DemandeResumeResponse;
import sn.syscad.dossiers.api.DossierResponse;
import sn.syscad.dossiers.api.MetaResponse;
import sn.syscad.dossiers.api.PageResponse;
import sn.syscad.dossiers.api.ParcelleResponse;
import sn.syscad.dossiers.api.PieceResponse;
import sn.syscad.dossiers.api.ProprietaireRequest;
import sn.syscad.dossiers.api.ProprietaireResponse;
import sn.syscad.dossiers.api.PutDossierRequest;
import sn.syscad.dossiers.api.StatutRequest;
import sn.syscad.dossiers.api.StatutResponse;
import sn.syscad.dossiers.api.VersionDossierResponse;
import sn.syscad.dossiers.domain.Dossier;
import sn.syscad.dossiers.domain.Piece;
import sn.syscad.dossiers.domain.Proprietaire;
import sn.syscad.dossiers.domain.StatutParcelle;
import sn.syscad.dossiers.persistence.JdbcDepotDossier.DossierSnapshot;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.security.UserRole;
import sn.syscad.dossiers.traitement.CatalogueParcelles;
import sn.syscad.dossiers.traitement.FicheParcelle;
import sn.syscad.dossiers.web.ApiException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class DossierService {
  private static final String AVERTISSEMENT =
      "Informations administratives à titre informatif. Elles ne constituent ni une décision juridique ni une décision foncière.";

  private final DepotDossier depot;
  private final DepotDemande depotDemandes;
  private final DepotPieces depotPieces;
  private final JournalOperations journal;
  private final CatalogueParcelles catalogue;
  private final ObjectMapper objectMapper;

  public DossierService(
      DepotDossier depot,
      DepotDemande depotDemandes,
      DepotPieces depotPieces,
      JournalOperations journal,
      CatalogueParcelles catalogue,
      ObjectMapper objectMapper) {
    this.depot = depot;
    this.depotDemandes = depotDemandes;
    this.depotPieces = depotPieces;
    this.journal = journal;
    this.catalogue = catalogue;
    this.objectMapper = objectMapper;
  }

  @Transactional
  public ResultatDossier enregistrer(
      UUID parcelleId,
      PutDossierRequest request,
      Integer versionAttendue,
      UserIdentity identity,
      String requestId) {
    var existant = depot.trouverParParcelle(parcelleId);
    if (existant.isPresent()) {
      Dossier dossier = existant.get();
      if (versionAttendue == null) {
        throw new ApiException(
            HttpStatus.PRECONDITION_REQUIRED,
            "PRECONDITION_REQUISE",
            "L'en-tête If-Match est obligatoire pour modifier un dossier existant.");
      }
      if (versionAttendue != dossier.versionId()) {
        throw versionObsolete();
      }
      List<Proprietaire> proprietaires =
          proprietaires(request.proprietaires(), dossier.proprietaires());
      if (dossier.memeContenu(request.etat(), proprietaires, request.notes())) {
        return new ResultatDossier(dossier, false, false);
      }
      Instant maintenant = Instant.now();
      Dossier modifie =
          dossier.nouvelleVersion(
              request.etat(), proprietaires, request.notes(), identity.userId(), maintenant);
      if (!depot.remplacer(modifie, versionAttendue, "MISE_A_JOUR")) {
        throw versionObsolete();
      }
      journal.enregistrer(
          identity, "MISE_A_JOUR_DOSSIER", "DOSSIER", dossier.id().toString(), null, requestId);
      return new ResultatDossier(modifie, false, true);
    }

    FicheParcelle fiche = catalogue.obtenirFiche(parcelleId, requestId);
    Instant maintenant = Instant.now();
    Dossier cree =
        new Dossier(
            UUID.randomUUID(),
            parcelleId,
            fiche.referenceCadastrale(),
            request.etat(),
            proprietaires(request.proprietaires(), List.of()),
            request.notes(),
            1,
            maintenant,
            identity.userId(),
            maintenant,
            identity.userId(),
            List.of());
    depot.creer(cree, "CREATION");
    journal.enregistrer(
        identity, "CREATION_DOSSIER", "DOSSIER", cree.id().toString(), null, requestId);
    return new ResultatDossier(cree, true, true);
  }

  @Transactional
  public DossierResponse consulter(UUID parcelleId, UserIdentity identity, String requestId) {
    Dossier dossier =
        depot
            .trouverParParcelle(parcelleId)
            .orElseGet(
                () -> {
                  catalogue.obtenirFiche(parcelleId, requestId);
                  throw new ApiException(
                      HttpStatus.NOT_FOUND,
                      "DOSSIER_INTROUVABLE",
                      "Aucun dossier n'existe pour cette parcelle.");
                });
    ParcelleResponse parcelle = null;
    List<String> avertissements = new ArrayList<>();
    try {
      FicheParcelle fiche = catalogue.obtenirFiche(parcelleId, requestId);
      parcelle = new ParcelleResponse(fiche.commune(), fiche.statut(), fiche.referenceCadastrale());
    } catch (ApiException exception) {
      if (exception.status() == HttpStatus.NOT_FOUND) {
        avertissements.add("PARCELLE_NON_DISPONIBLE");
      } else if (exception.status() == HttpStatus.SERVICE_UNAVAILABLE) {
        avertissements.add("PARCELLE_NON_VERIFIEE");
      } else {
        throw exception;
      }
    }
    journal.enregistrer(
        identity, "CONSULTATION_DOSSIER", "DOSSIER", dossier.id().toString(), null, requestId);
    return reponse(dossier, identity.role(), parcelle, avertissements);
  }

  @Transactional
  public PageResponse<VersionDossierResponse> historique(
      UUID parcelleId, int page, int taille, UserIdentity identity, String requestId) {
    Dossier dossier = trouver(parcelleId);
    List<VersionDossierResponse> versions =
        depot.historique(dossier.id(), (page - 1) * taille, taille).stream()
            .map(version -> versionResponse(version, identity.role()))
            .toList();
    journal.enregistrer(
        identity,
        "CONSULTATION_HISTORIQUE_DOSSIER",
        "DOSSIER",
        dossier.id().toString(),
        null,
        requestId);
    return new PageResponse<>(versions, page, taille, depot.nombreVersions(dossier.id()));
  }

  @Transactional
  public StatutParcelle ajouterStatut(
      UUID parcelleId, StatutRequest request, UserIdentity identity, String requestId) {
    Dossier dossier = trouver(parcelleId);
    Instant maintenant = Instant.now();
    StatutParcelle statut =
        new StatutParcelle(
            UUID.randomUUID(),
            request.categorie(),
            request.libelle(),
            request.dateEffet(),
            request.source(),
            request.reference(),
            dossier.versionId() + 1,
            maintenant,
            identity.userId());
    Dossier modifie = dossier.avecStatut(statut, identity.userId(), maintenant);
    depot.ajouterStatut(dossier.id(), statut);
    if (!depot.remplacer(modifie, dossier.versionId(), "AJOUT_STATUT")) {
      throw versionObsolete();
    }
    journal.enregistrer(
        identity, "AJOUT_STATUT", "DOSSIER", dossier.id().toString(), null, requestId);
    return statut;
  }

  @Transactional
  public Dossier assurerCreationImplicite(
      UUID parcelleId, String referenceCadastrale, UserIdentity identity, String requestId) {
    var existant = depot.trouverParParcelle(parcelleId);
    if (existant.isPresent()) {
      return existant.get();
    }
    Instant maintenant = Instant.now();
    Dossier dossier =
        new Dossier(
            UUID.randomUUID(),
            parcelleId,
            referenceCadastrale,
            "ouvert",
            List.of(),
            null,
            1,
            maintenant,
            identity.userId(),
            maintenant,
            identity.userId(),
            List.of());
    depot.creer(dossier, "CREATION_AUTO");
    journal.enregistrer(
        identity, "CREATION_AUTO_DOSSIER", "DOSSIER", dossier.id().toString(), null, requestId);
    return dossier;
  }

  public DossierResponse reponse(
      Dossier dossier, UserRole role, ParcelleResponse parcelle, List<String> avertissements) {
    return reponse(dossier, role, parcelle, avertissements, true);
  }

  private DossierResponse reponse(
      Dossier dossier,
      UserRole role,
      ParcelleResponse parcelle,
      List<String> avertissements,
      boolean inclureRessourcesLiees) {
    boolean masquer = role == UserRole.AUTORITE_VALIDATION;
    List<ProprietaireResponse> proprietaires =
        dossier.proprietaires().stream()
            .map(
                proprietaire ->
                    new ProprietaireResponse(
                        proprietaire.id(),
                        proprietaire.nom(),
                        proprietaire.type(),
                        proprietaire.qualite(),
                        proprietaire.quotePart(),
                        masquer ? null : proprietaire.contact()))
            .toList();
    List<StatutResponse> statuts = dossier.statuts().stream().map(this::statutResponse).toList();
    List<DemandeResumeResponse> demandes =
        inclureRessourcesLiees
            ? depotDemandes.listerPourDossier(dossier.parcelleId()).stream()
                .map(
                    demande ->
                        new DemandeResumeResponse(
                            demande.id(),
                            demande.numeroSuivi(),
                            demande.type(),
                            demande.etat(),
                            demande.creeLe(),
                            demande.lastUpdated()))
                .toList()
            : List.of();
    List<PieceResponse> pieces =
        inclureRessourcesLiees
            ? depotPieces.lister(dossier.id()).stream().map(this::pieceResponse).toList()
            : List.of();
    return new DossierResponse(
        dossier.id(),
        dossier.parcelleId(),
        dossier.referenceCadastrale(),
        dossier.etat(),
        parcelle,
        proprietaires,
        statuts,
        demandes,
        pieces,
        masquer ? null : dossier.notes(),
        new MetaResponse(dossier.versionId(), dossier.lastUpdated()),
        List.copyOf(avertissements),
        AVERTISSEMENT);
  }

  private VersionDossierResponse versionResponse(
      DepotDossier.VersionDossier version, UserRole role) {
    try {
      DossierSnapshot snapshot = objectMapper.readValue(version.contenu(), DossierSnapshot.class);
      Dossier dossier =
          new Dossier(
              snapshot.id(),
              snapshot.parcelleId(),
              snapshot.referenceCadastrale(),
              snapshot.etat(),
              snapshot.proprietaires(),
              snapshot.notes(),
              snapshot.versionId(),
              snapshot.creeLe(),
              version.auteur(),
              snapshot.lastUpdated(),
              version.auteur(),
              snapshot.statuts());
      return new VersionDossierResponse(
          version.versionId(),
          version.date(),
          version.auteur(),
          version.action(),
          reponse(dossier, role, null, List.of(), false));
    } catch (JacksonException exception) {
      throw new IllegalStateException("Impossible de lire une version du dossier.", exception);
    }
  }

  private Dossier trouver(UUID parcelleId) {
    return depot
        .trouverParParcelle(parcelleId)
        .orElseThrow(
            () ->
                new ApiException(
                    HttpStatus.NOT_FOUND,
                    "DOSSIER_INTROUVABLE",
                    "Aucun dossier n'existe pour cette parcelle."));
  }

  private List<Proprietaire> proprietaires(
      List<ProprietaireRequest> demandes, List<Proprietaire> existants) {
    var resultat = new ArrayList<Proprietaire>();
    for (int index = 0; index < demandes.size(); index++) {
      ProprietaireRequest demande = demandes.get(index);
      UUID id = UUID.randomUUID();
      if (index < existants.size()) {
        Proprietaire existant = existants.get(index);
        if (existant.nom().equals(demande.nom())
            && existant.type().equals(demande.type())
            && existant.qualite().equals(demande.qualite())
            && java.util.Objects.equals(existant.quotePart(), demande.quotePart())
            && java.util.Objects.equals(existant.contact(), demande.contact())) {
          id = existant.id();
        }
      }
      resultat.add(
          new Proprietaire(
              id,
              demande.nom(),
              demande.type(),
              demande.qualite(),
              demande.quotePart(),
              demande.contact()));
    }
    return List.copyOf(resultat);
  }

  private StatutResponse statutResponse(StatutParcelle statut) {
    return new StatutResponse(
        statut.id(),
        statut.categorie(),
        statut.libelle(),
        statut.dateEffet(),
        statut.source(),
        statut.reference(),
        statut.versionId(),
        statut.creeLe(),
        statut.creePar());
  }

  private PieceResponse pieceResponse(Piece piece) {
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

  private ApiException versionObsolete() {
    return new ApiException(
        HttpStatus.PRECONDITION_FAILED,
        "VERSION_OBSOLETE",
        "La version du dossier a changé depuis sa lecture.");
  }

  public record ResultatDossier(Dossier dossier, boolean cree, boolean modifie) {}
}
