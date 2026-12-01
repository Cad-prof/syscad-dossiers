package sn.syscad.dossiers.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import sn.syscad.dossiers.application.JournalOperations;
import sn.syscad.dossiers.security.UserIdentity;

@Repository
public class JdbcJournalOperations implements JournalOperations {
  private final JdbcTemplate jdbc;

  public JdbcJournalOperations(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void enregistrer(
      UserIdentity identity,
      String typeOperation,
      String objetType,
      String objetId,
      String justification,
      String requestId) {
    jdbc.update(
        """
        INSERT INTO journal.operation
          (date_operation, auteur, role, type_operation, objet_type, objet_id, justification, request_id)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """,
        Timestamp.from(Instant.now()),
        identity.userId(),
        identity.role().name(),
        typeOperation,
        objetType,
        objetId,
        justification,
        requestId);
  }
}
