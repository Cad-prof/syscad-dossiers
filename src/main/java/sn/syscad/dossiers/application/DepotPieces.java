package sn.syscad.dossiers.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import sn.syscad.dossiers.domain.Piece;

public interface DepotPieces {
  void enregistrer(Piece piece);

  Optional<Piece> trouver(UUID dossierId, UUID pieceId);

  List<Piece> lister(UUID dossierId);
}
