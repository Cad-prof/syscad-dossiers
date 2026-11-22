package sn.syscad.dossiers.security;

import java.util.Arrays;
import java.util.Optional;

public enum UserRole {
  ADMIN,
  AGENT_CONTROLE,
  AUTORITE_VALIDATION,
  UTILISATEUR_AUTORISE,
  GESTIONNAIRE_DOSSIERS;

  public static Optional<UserRole> fromHeader(String value) {
    return Arrays.stream(values()).filter(role -> role.name().equals(value)).findFirst();
  }
}
