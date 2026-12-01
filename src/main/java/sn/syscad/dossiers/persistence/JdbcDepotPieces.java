package sn.syscad.dossiers.persistence;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import sn.syscad.dossiers.application.DepotPieces;
import sn.syscad.dossiers.domain.Piece;

@Repository
public class JdbcDepotPieces implements DepotPieces {
  private final JdbcTemplate jdbc;

  public JdbcDepotPieces(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void enregistrer(Piece piece) {
    jdbc.update(
        """
        INSERT INTO dossier.piece
          (id, dossier_id, demande_id, nom_original, type_mime, taille, sha256, type, description, depose_le, depose_par)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        piece.id(),
        piece.dossierId(),
        piece.demandeId(),
        piece.nomOriginal(),
        piece.typeMime(),
        piece.taille(),
        piece.sha256(),
        piece.type(),
        piece.description(),
        Timestamp.from(piece.deposeLe()),
        piece.deposePar());
  }

  @Override
  public Optional<Piece> trouver(UUID dossierId, UUID pieceId) {
    return jdbc
        .query(
            """
            SELECT id, dossier_id, demande_id, nom_original, type_mime, taille, sha256,
                   type, description, depose_le, depose_par
            FROM dossier.piece WHERE dossier_id = ? AND id = ?
            """,
            pieceRowMapper(),
            dossierId,
            pieceId)
        .stream()
        .findFirst();
  }

  @Override
  public List<Piece> lister(UUID dossierId) {
    return jdbc.query(
        """
        SELECT id, dossier_id, demande_id, nom_original, type_mime, taille, sha256,
               type, description, depose_le, depose_par
        FROM dossier.piece WHERE dossier_id = ? ORDER BY depose_le, id
        """,
        pieceRowMapper(),
        dossierId);
  }

  private org.springframework.jdbc.core.RowMapper<Piece> pieceRowMapper() {
    return (rs, rowNum) ->
        new Piece(
            rs.getObject("id", UUID.class),
            rs.getObject("dossier_id", UUID.class),
            rs.getObject("demande_id", UUID.class),
            rs.getString("nom_original"),
            rs.getString("type_mime"),
            rs.getLong("taille"),
            rs.getString("sha256"),
            rs.getString("type"),
            rs.getString("description"),
            rs.getTimestamp("depose_le").toInstant(),
            rs.getString("depose_par"));
  }
}
