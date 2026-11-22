package sn.syscad.dossiers.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Dossier(
    UUID id,
    UUID parcelleId,
    String referenceCadastrale,
    String etat,
    List<Proprietaire> proprietaires,
    String notes,
    int versionId,
    Instant creeLe,
    String creePar,
    Instant lastUpdated,
    String misAJourPar,
    List<StatutParcelle> statuts) {

  public Dossier {
    proprietaires = List.copyOf(proprietaires);
    statuts = List.copyOf(statuts);
  }

  public boolean memeContenu(
      String nouvelEtat, List<Proprietaire> nouveauxProprietaires, String nouvellesNotes) {
    return etat.equals(nouvelEtat)
        && proprietaires.equals(nouveauxProprietaires)
        && java.util.Objects.equals(notes, nouvellesNotes);
  }

  public Dossier nouvelleVersion(
      String nouvelEtat,
      List<Proprietaire> nouveauxProprietaires,
      String nouvellesNotes,
      String auteur,
      Instant date) {
    return new Dossier(
        id,
        parcelleId,
        referenceCadastrale,
        nouvelEtat,
        nouveauxProprietaires,
        nouvellesNotes,
        versionId + 1,
        creeLe,
        creePar,
        date,
        auteur,
        statuts);
  }

  public Dossier avecStatut(StatutParcelle statut, String auteur, Instant date) {
    var nouveauxStatuts = new java.util.ArrayList<>(statuts);
    nouveauxStatuts.add(statut);
    return new Dossier(
        id,
        parcelleId,
        referenceCadastrale,
        etat,
        proprietaires,
        notes,
        versionId + 1,
        creeLe,
        creePar,
        date,
        auteur,
        nouveauxStatuts);
  }
}
