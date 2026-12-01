package sn.syscad.dossiers.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.syscad.dossiers.api.BeneficiaireResponse;
import sn.syscad.dossiers.api.DemandeExtraitRequest;
import sn.syscad.dossiers.api.DemandeReattributionRequest;
import sn.syscad.dossiers.api.DemandeResponse;
import sn.syscad.dossiers.api.DemandeResumeResponse;
import sn.syscad.dossiers.api.DemandeurRequest;
import sn.syscad.dossiers.api.DemandeurResponse;
import sn.syscad.dossiers.api.HistoriqueDemandeResponse;
import sn.syscad.dossiers.api.MetaResponse;
import sn.syscad.dossiers.api.PageResponse;
import sn.syscad.dossiers.api.TransitionRequest;
import sn.syscad.dossiers.domain.ActionDemande;
import sn.syscad.dossiers.domain.BeneficiaireSouhaite;
import sn.syscad.dossiers.domain.Demande;
import sn.syscad.dossiers.domain.Demandeur;
import sn.syscad.dossiers.domain.Dossier;
import sn.syscad.dossiers.domain.EtatDemande;
import sn.syscad.dossiers.domain.HistoriqueDemande;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.security.UserRole;
import sn.syscad.dossiers.traitement.CatalogueParcelles;
import sn.syscad.dossiers.traitement.FicheParcelle;
import sn.syscad.dossiers.web.ApiException;

@Service
public class DemandeService {
  private static final String AVERTISSEMENT =
      "Le suivi de la demande est administratif et ne constitue aucune décision juridique ou foncière.";

  private final DepotDemande depot;
  private final DossierService dossierService;
  private final CatalogueParcelles catalogue;
  private final JournalOperations journal;

  public DemandeService(
      DepotDemande depot,
      DossierService dossierService,
      CatalogueParcelles catalogue,
      JournalOperations journal) {
    this.depot = depot;
    this.dossierService = dossierService;
    this.catalogue = catalogue;
    this.journal = journal;
  }

  @Transactional
  public Demande deposerExtrait(
      UUID parcelleId, DemandeExtraitRequest request, UserIdentity identity, String requestId) {
    FicheParcelle fiche = verifierParcelle(parcelleId, request.referenceCadastrale(), requestId);
    return creer(
        parcelleId,
        fiche.referenceCadastrale(),
        "EXTRAIT_PLAN",
        demandeur(request.demandeur()),
        request.objet(),
        null,
        null,
        identity,
        requestId);
  }

  @Transactional
  public Demande deposerReattribution(
      UUID parcelleId,
      DemandeReattributionRequest request,
      UserIdentity identity,
      String requestId) {
    FicheParcelle fiche = verifierParcelle(parcelleId, request.referenceCadastrale(), requestId);
    BeneficiaireSouhaite beneficiaire =
        request.beneficiaireSouhaite() == null
            ? null
            : new BeneficiaireSouhaite(
                request.beneficiaireSouhaite().nom(), request.beneficiaireSouhaite().type());
    return creer(
        parcelleId,
        fiche.referenceCadastrale(),
        "REATTRIBUTION",
        demandeur(request.demandeur()),
        null,
        request.motif(),
        beneficiaire,
        identity,
        requestId);
  }

  @Transactional(readOnly = true)
  public PageResponse<DemandeResumeResponse> lister(
      UUID parcelleId,
      String type,
      String etat,
      LocalDate depuis,
      int page,
      int taille,
      UserIdentity identity,
      String requestId) {
    catalogue.obtenirFiche(parcelleId, requestId);
    if (type != null && !List.of("EXTRAIT_PLAN", "REATTRIBUTION").contains(type)) {
      throw parametreInvalide("Le filtre type est inconnu.");
    }
    if (etat != null) {
      try {
        EtatDemande.depuis(etat);
      } catch (IllegalArgumentException exception) {
        throw parametreInvalide("Le filtre etat est inconnu.");
      }
    }
    String auteur = identity.role() == UserRole.UTILISATEUR_AUTORISE ? identity.userId() : null;
    List<DemandeResumeResponse> resultats =
        depot.lister(parcelleId, type, etat, depuis, auteur, (page - 1) * taille, taille).stream()
            .map(
                demande ->
                    new DemandeResumeResponse(
                        demande.id(),
                        demande.numeroSuivi(),
                        demande.type(),
                        demande.etat(),
                        demande.creeLe(),
                        demande.lastUpdated()))
            .toList();
    long total = depot.compter(parcelleId, type, etat, depuis, auteur);
    return new PageResponse<>(resultats, page, taille, total);
  }

  @Transactional(readOnly = true)
  public Demande suivre(UUID parcelleId, UUID demandeId, UserIdentity identity) {
    Demande demande = trouverVisible(parcelleId, demandeId, identity);
    return demande;
  }

  @Transactional
  public Demande transitionner(
      UUID parcelleId,
      UUID demandeId,
      TransitionRequest request,
      Integer versionAttendue,
      UserIdentity identity,
      String requestId) {
    if (versionAttendue == null) {
      throw new ApiException(
          HttpStatus.PRECONDITION_REQUIRED,
          "PRECONDITION_REQUISE",
          "L'en-tête If-Match est obligatoire pour faire avancer une demande.");
    }
    Demande demande = trouverVisible(parcelleId, demandeId, identity);
    if (demande.versionId() != versionAttendue) {
      throw versionObsolete();
    }

    ActionDemande action = ActionDemande.valueOf(request.action());
    EtatDemande nouvelEtat =
        sn.syscad.dossiers.domain.CycleDemande.transition(
                EtatDemande.depuis(demande.etat()), action)
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.CONFLICT,
                        "TRANSITION_INTERDITE",
                        "Cette action n'est pas permise depuis l'état actuel."));
    verifierTransition(request, action);
    Instant maintenant = Instant.now();
    String issue = action == ActionDemande.CLORE ? request.issue() : demande.issue();
    Demande miseAJour =
        demande.transition(
            nouvelEtat, action, issue, request.motif(), identity.userId(), maintenant);
    if (!depot.remplacer(miseAJour, versionAttendue, action.name(), request.motif())) {
      throw versionObsolete();
    }
    journal.enregistrer(
        identity,
        "TRANSITION_DEMANDE",
        "DEMANDE",
        demande.id().toString(),
        action.name(),
        requestId);
    return miseAJour;
  }

  public DemandeResponse reponse(Demande demande) {
    return new DemandeResponse(
        demande.id(),
        demande.numeroSuivi(),
        demande.type(),
        demande.parcelleId(),
        demande.referenceCadastrale(),
        demande.etat(),
        new DemandeurResponse(
            demande.demandeur().nom(),
            demande.demandeur().qualite(),
            demande.demandeur().contact()),
        demande.objet(),
        demande.motif(),
        demande.beneficiaireSouhaite() == null
            ? null
            : new BeneficiaireResponse(
                demande.beneficiaireSouhaite().nom(), demande.beneficiaireSouhaite().type()),
        demande.issue(),
        demande.creeLe(),
        demande.creePar(),
        demande.historique().stream().map(this::historiqueResponse).toList(),
        new MetaResponse(demande.versionId(), demande.lastUpdated()),
        AVERTISSEMENT);
  }

  private Demande creer(
      UUID parcelleId,
      String reference,
      String type,
      Demandeur demandeur,
      String objet,
      String motif,
      BeneficiaireSouhaite beneficiaire,
      UserIdentity identity,
      String requestId) {
    Dossier dossier =
        dossierService.assurerCreationImplicite(parcelleId, reference, identity, requestId);
    Instant maintenant = Instant.now();
    int annee = maintenant.atZone(ZoneOffset.UTC).getYear();
    String numero = depot.prochainNumero(type, annee);
    UUID id = UUID.randomUUID();
    var creation =
        new HistoriqueDemande(1, maintenant, identity.userId(), "CREATION", null, "deposee", null);
    Demande demande =
        new Demande(
            id,
            dossier.id(),
            parcelleId,
            reference,
            numero,
            type,
            "deposee",
            demandeur,
            objet,
            motif,
            beneficiaire,
            null,
            maintenant,
            identity.userId(),
            1,
            maintenant,
            List.of(creation));
    depot.creer(demande);
    journal.enregistrer(identity, "CREATION_DEMANDE", "DEMANDE", id.toString(), null, requestId);
    return demande;
  }

  private FicheParcelle verifierParcelle(UUID parcelleId, String reference, String requestId) {
    FicheParcelle fiche = catalogue.obtenirFiche(parcelleId, requestId);
    if (reference != null && !reference.equals(fiche.referenceCadastrale())) {
      throw new ApiException(
          HttpStatus.UNPROCESSABLE_CONTENT,
          "REFERENCE_INCOHERENTE",
          "La référence cadastrale fournie ne correspond pas à celle de la parcelle.");
    }
    return fiche;
  }

  private Demande trouverVisible(UUID parcelleId, UUID demandeId, UserIdentity identity) {
    return depot
        .trouver(demandeId, parcelleId)
        .filter(
            demande ->
                identity.role() != UserRole.UTILISATEUR_AUTORISE
                    || demande.creePar().equals(identity.userId()))
        .orElseThrow(
            () ->
                new ApiException(
                    HttpStatus.NOT_FOUND, "DEMANDE_INTROUVABLE", "La demande est introuvable."));
  }

  private void verifierTransition(TransitionRequest request, ActionDemande action) {
    if ((action == ActionDemande.DEMANDER_COMPLEMENT || action == ActionDemande.CLORE)
        && (request.motif() == null || request.motif().trim().length() < 10)) {
      throw new ApiException(
          HttpStatus.UNPROCESSABLE_CONTENT,
          "MOTIF_INVALIDE",
          "Un motif d'au moins 10 caractères est requis pour cette transition.");
    }
    if (action == ActionDemande.CLORE && request.issue() == null) {
      throw new ApiException(
          HttpStatus.UNPROCESSABLE_CONTENT,
          "ISSUE_REQUISE",
          "L'issue est obligatoire pour clôturer une demande.");
    }
    if (action != ActionDemande.CLORE && request.issue() != null) {
      throw new ApiException(
          HttpStatus.UNPROCESSABLE_CONTENT,
          "ISSUE_INVALIDE",
          "L'issue ne peut être renseignée qu'à la clôture.");
    }
  }

  private Demandeur demandeur(DemandeurRequest request) {
    return new Demandeur(request.nom(), request.qualite(), request.contact());
  }

  private HistoriqueDemandeResponse historiqueResponse(HistoriqueDemande historique) {
    return new HistoriqueDemandeResponse(
        historique.versionId(),
        historique.date(),
        historique.auteur(),
        historique.action(),
        historique.de(),
        historique.vers(),
        historique.motif());
  }

  private ApiException versionObsolete() {
    return new ApiException(
        HttpStatus.PRECONDITION_FAILED,
        "VERSION_OBSOLETE",
        "La version de la demande a changé depuis sa lecture.");
  }

  private ApiException parametreInvalide(String detail) {
    return new ApiException(HttpStatus.BAD_REQUEST, "PARAMETRE_INVALIDE", detail);
  }
}
