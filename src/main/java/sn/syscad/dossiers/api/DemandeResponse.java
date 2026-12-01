package sn.syscad.dossiers.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DemandeResponse(
    UUID id,
    String numeroSuivi,
    String type,
    UUID parcelleId,
    String referenceCadastrale,
    String etat,
    DemandeurResponse demandeur,
    String objet,
    String motif,
    BeneficiaireResponse beneficiaireSouhaite,
    String issue,
    Instant creeLe,
    String creePar,
    List<HistoriqueDemandeResponse> historique,
    MetaResponse meta,
    String avertissement) {
  public DemandeResponse {
    historique = List.copyOf(historique);
  }
}
