package sn.syscad.dossiers.traitement;

import java.util.UUID;

public interface CatalogueParcelles {
  FicheParcelle obtenirFiche(UUID parcelleId, String requestId);

  PageParcelles rechercher(
      String commune, String reference, int page, int taille, String requestId);
}
