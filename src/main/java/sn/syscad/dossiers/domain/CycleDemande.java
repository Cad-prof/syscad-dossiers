package sn.syscad.dossiers.domain;

import java.util.Map;
import java.util.Optional;

public final class CycleDemande {
  private static final Map<EtatDemande, Map<ActionDemande, EtatDemande>> TRANSITIONS =
      Map.of(
          EtatDemande.DEPOSEE, Map.of(ActionDemande.PRENDRE_EN_CHARGE, EtatDemande.EN_COURS),
          EtatDemande.EN_COURS,
              Map.of(
                  ActionDemande.DEMANDER_COMPLEMENT,
                  EtatDemande.A_COMPLETER,
                  ActionDemande.CLORE,
                  EtatDemande.CLOTUREE),
          EtatDemande.A_COMPLETER, Map.of(ActionDemande.REPRENDRE, EtatDemande.EN_COURS),
          EtatDemande.CLOTUREE, Map.of(ActionDemande.ARCHIVER, EtatDemande.ARCHIVEE),
          EtatDemande.ARCHIVEE, Map.of());

  private CycleDemande() {}

  public static Optional<EtatDemande> transition(EtatDemande etat, ActionDemande action) {
    return Optional.ofNullable(TRANSITIONS.getOrDefault(etat, Map.of()).get(action));
  }
}
