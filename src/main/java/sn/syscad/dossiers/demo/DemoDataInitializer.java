package sn.syscad.dossiers.demo;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import sn.syscad.dossiers.api.DemandeExtraitRequest;
import sn.syscad.dossiers.api.DemandeReattributionRequest;
import sn.syscad.dossiers.api.DemandeurRequest;
import sn.syscad.dossiers.api.ProprietaireRequest;
import sn.syscad.dossiers.api.PutDossierRequest;
import sn.syscad.dossiers.api.StatutRequest;
import sn.syscad.dossiers.api.TransitionRequest;
import sn.syscad.dossiers.application.DemandeService;
import sn.syscad.dossiers.application.DepotDemande;
import sn.syscad.dossiers.application.DepotDossier;
import sn.syscad.dossiers.application.DossierService;
import sn.syscad.dossiers.domain.ActionDemande;
import sn.syscad.dossiers.domain.Demande;
import sn.syscad.dossiers.security.UserIdentity;
import sn.syscad.dossiers.security.UserRole;
import sn.syscad.dossiers.traitement.CatalogueParcelles;
import sn.syscad.dossiers.web.ApiException;

@Component
@Profile("demo")
public class DemoDataInitializer implements CommandLineRunner {
  private static final Logger LOGGER = LoggerFactory.getLogger(DemoDataInitializer.class);
  private static final UserIdentity IDENTITE_DEMO =
      new UserIdentity("demo-syscad-dossiers", UserRole.GESTIONNAIRE_DOSSIERS);
  private static final String REQUEST_ID = "syscad-dossiers-demo";

  private final CatalogueParcelles catalogue;
  private final DepotDossier depotDossier;
  private final DepotDemande depotDemande;
  private final DossierService dossierService;
  private final DemandeService demandeService;

  public DemoDataInitializer(
      CatalogueParcelles catalogue,
      DepotDossier depotDossier,
      DepotDemande depotDemande,
      DossierService dossierService,
      DemandeService demandeService) {
    this.catalogue = catalogue;
    this.depotDossier = depotDossier;
    this.depotDemande = depotDemande;
    this.dossierService = dossierService;
    this.demandeService = demandeService;
  }

  @Override
  public void run(String... args) {
    try {
      var parcelles = catalogue.rechercher("Commune Test A", null, 0, 10, REQUEST_ID).contenu();
      if (parcelles.isEmpty()) {
        LOGGER.info("Aucune parcelle publiée trouvée; le jeu de démonstration reste vide.");
        return;
      }

      for (int index = 0; index < Math.min(5, parcelles.size()); index++) {
        var parcelle = parcelles.get(index);
        if (depotDossier.trouverParParcelle(parcelle.id()).isPresent()) {
          continue;
        }
        var proprietaire =
            new ProprietaireRequest(
                "Propriétaire Test " + (index + 1),
                "PERSONNE_PHYSIQUE",
                "PROPRIETAIRE",
                null,
                null);
        dossierService.enregistrer(
            parcelle.id(),
            new PutDossierRequest("ouvert", List.of(proprietaire), null),
            null,
            IDENTITE_DEMO,
            REQUEST_ID);
        dossierService.ajouterStatut(
            parcelle.id(),
            new StatutRequest(
                "CADASTRAL",
                "Statut de démonstration " + (index + 1),
                java.time.LocalDate.now(),
                "FACTICE",
                null),
            IDENTITE_DEMO,
            REQUEST_ID);
      }

      for (int index = 0; index < Math.min(4, parcelles.size()); index++) {
        var parcelle = parcelles.get(index);
        if (depotDemande.compter(parcelle.id(), null, null, null, null) > 0) {
          continue;
        }
        Demande demande;
        if (index < 2) {
          demande =
              demandeService.deposerExtrait(
                  parcelle.id(),
                  new DemandeExtraitRequest(
                      new DemandeurRequest("Demandeur Test " + (index + 1), "PROPRIETAIRE", null),
                      "Extrait factice de démonstration pour la parcelle",
                      parcelle.referenceCadastrale()),
                  IDENTITE_DEMO,
                  REQUEST_ID);
        } else {
          demande =
              demandeService.deposerReattribution(
                  parcelle.id(),
                  new DemandeReattributionRequest(
                      new DemandeurRequest("Demandeur Test " + (index + 1), "PROPRIETAIRE", null),
                      "Motif factice de démonstration sans effet foncier",
                      null,
                      parcelle.referenceCadastrale()),
                  IDENTITE_DEMO,
                  REQUEST_ID);
        }
        if (index == 1) {
          demande =
              demandeService.transitionner(
                  parcelle.id(),
                  demande.id(),
                  new TransitionRequest(ActionDemande.PRENDRE_EN_CHARGE.name(), null, null),
                  demande.versionId(),
                  IDENTITE_DEMO,
                  REQUEST_ID);
        } else if (index == 2) {
          demande =
              demandeService.transitionner(
                  parcelle.id(),
                  demande.id(),
                  new TransitionRequest(ActionDemande.PRENDRE_EN_CHARGE.name(), null, null),
                  demande.versionId(),
                  IDENTITE_DEMO,
                  REQUEST_ID);
          demandeService.transitionner(
              parcelle.id(),
              demande.id(),
              new TransitionRequest(
                  ActionDemande.DEMANDER_COMPLEMENT.name(),
                  null,
                  "Informations complémentaires factices"),
              demande.versionId(),
              IDENTITE_DEMO,
              REQUEST_ID);
        } else if (index == 3) {
          demande =
              demandeService.transitionner(
                  parcelle.id(),
                  demande.id(),
                  new TransitionRequest(ActionDemande.PRENDRE_EN_CHARGE.name(), null, null),
                  demande.versionId(),
                  IDENTITE_DEMO,
                  REQUEST_ID);
          demandeService.transitionner(
              parcelle.id(),
              demande.id(),
              new TransitionRequest(
                  ActionDemande.CLORE.name(), "TRAITEE", "Traitement factice terminé"),
              demande.versionId(),
              IDENTITE_DEMO,
              REQUEST_ID);
        }
      }
      LOGGER.info(
          "Jeu de démonstration chargé à partir des parcelles publiées de syscad-traitement.");
    } catch (ApiException exception) {
      if (exception.status().is5xxServerError()) {
        LOGGER.warn(
            "syscad-traitement est indisponible; aucune donnée de démonstration n'a été chargée.");
        return;
      }
      throw exception;
    }
  }
}
