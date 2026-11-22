package sn.syscad.dossiers.application;

import sn.syscad.dossiers.security.UserIdentity;

public interface JournalOperations {
  void enregistrer(
      UserIdentity identity,
      String typeOperation,
      String objetType,
      String objetId,
      String justification,
      String requestId);
}
