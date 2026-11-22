package sn.syscad.dossiers.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import sn.syscad.dossiers.domain.Dossier;
import sn.syscad.dossiers.domain.StatutParcelle;

public interface DepotDossier {
  Optional<Dossier> trouverParParcelle(UUID parcelleId);

  void creer(Dossier dossier, String action);

  boolean remplacer(Dossier dossier, int versionAttendue, String action);

  void ajouterStatut(UUID dossierId, StatutParcelle statut);

  List<VersionDossier> historique(UUID dossierId, int offset, int taille);

  long nombreVersions(UUID dossierId);

  record VersionDossier(
      int versionId, Instant date, String auteur, String action, String contenu) {}
}
