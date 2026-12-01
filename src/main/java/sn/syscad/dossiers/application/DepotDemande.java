package sn.syscad.dossiers.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import sn.syscad.dossiers.domain.Demande;

public interface DepotDemande {
  String prochainNumero(String type, int annee);

  void creer(Demande demande);

  Optional<Demande> trouver(UUID demandeId, UUID parcelleId);

  List<Demande> lister(
      UUID parcelleId,
      String type,
      String etat,
      LocalDate depuis,
      String creePar,
      int offset,
      int taille);

  List<Demande> listerPourDossier(UUID parcelleId);

  long compter(UUID parcelleId, String type, String etat, LocalDate depuis, String creePar);

  boolean remplacer(Demande demande, int versionAttendue, String action, String motif);
}
