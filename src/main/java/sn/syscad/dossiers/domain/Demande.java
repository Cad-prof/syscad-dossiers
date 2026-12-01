package sn.syscad.dossiers.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Demande(
    UUID id,
    UUID dossierId,
    UUID parcelleId,
    String referenceCadastrale,
    String numeroSuivi,
    String type,
    String etat,
    Demandeur demandeur,
    String objet,
    String motif,
    BeneficiaireSouhaite beneficiaireSouhaite,
    String issue,
    Instant creeLe,
    String creePar,
    int versionId,
    Instant lastUpdated,
    List<HistoriqueDemande> historique) {

  public Demande {
    historique = List.copyOf(historique);
  }

  public Demande transition(
      EtatDemande nouvelEtat,
      ActionDemande action,
      String nouvelleIssue,
      String motifTransition,
      String auteur,
      Instant date) {
    var versions = new java.util.ArrayList<>(historique);
    versions.add(
        new HistoriqueDemande(
            versionId + 1,
            date,
            auteur,
            action.name(),
            etat,
            nouvelEtat.valeur(),
            motifTransition));
    return new Demande(
        id,
        dossierId,
        parcelleId,
        referenceCadastrale,
        numeroSuivi,
        type,
        nouvelEtat.valeur(),
        demandeur,
        objet,
        motif,
        beneficiaireSouhaite,
        nouvelleIssue,
        creeLe,
        creePar,
        versionId + 1,
        date,
        versions);
  }
}
