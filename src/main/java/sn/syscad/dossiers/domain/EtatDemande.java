package sn.syscad.dossiers.domain;

public enum EtatDemande {
  DEPOSEE("deposee"),
  EN_COURS("en_cours"),
  A_COMPLETER("a_completer"),
  CLOTUREE("cloturee"),
  ARCHIVEE("archivee");

  private final String valeur;

  EtatDemande(String valeur) {
    this.valeur = valeur;
  }

  public String valeur() {
    return valeur;
  }

  public static EtatDemande depuis(String valeur) {
    for (EtatDemande etat : values()) {
      if (etat.valeur.equals(valeur)) {
        return etat;
      }
    }
    throw new IllegalArgumentException("État de demande inconnu.");
  }
}
