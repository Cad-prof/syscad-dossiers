package sn.syscad.dossiers.application;

import java.io.IOException;
import java.util.UUID;

public interface StockagePieces {
  void enregistrer(UUID id, String typeMime, byte[] contenu) throws IOException;

  byte[] lire(UUID id, String typeMime) throws IOException;

  void supprimer(UUID id, String typeMime) throws IOException;
}
