package sn.syscad.dossiers.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sn.syscad.dossiers.application.DepotDossier;
import sn.syscad.dossiers.domain.Dossier;
import sn.syscad.dossiers.domain.Proprietaire;
import sn.syscad.dossiers.domain.StatutParcelle;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Repository
public class JdbcDepotDossier implements DepotDossier {
  private final JdbcTemplate jdbc;
  private final ObjectMapper objectMapper;

  public JdbcDepotDossier(JdbcTemplate jdbc, ObjectMapper objectMapper) {
    this.jdbc = jdbc;
    this.objectMapper = objectMapper;
  }

  @Override
  public Optional<Dossier> trouverParParcelle(UUID parcelleId) {
    return jdbc
        .query(
            """
            SELECT id, parcelle_id, reference_cadastrale, etat, proprietaires::text, notes,
                   version_id, cree_le, cree_par, mis_a_jour_le, mis_a_jour_par
            FROM dossier.dossier WHERE parcelle_id = ?
            """,
            dossierRowMapper(),
            parcelleId)
        .stream()
        .findFirst()
        .map(this::avecStatuts);
  }

  @Override
  @Transactional
  public void creer(Dossier dossier, String action) {
    jdbc.update(
        """
        INSERT INTO dossier.dossier
          (id, parcelle_id, reference_cadastrale, etat, proprietaires, notes, version_id,
           cree_le, cree_par, mis_a_jour_le, mis_a_jour_par)
        VALUES (?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?)
        """,
        dossier.id(),
        dossier.parcelleId(),
        dossier.referenceCadastrale(),
        dossier.etat(),
        json(dossier.proprietaires()),
        dossier.notes(),
        dossier.versionId(),
        Timestamp.from(dossier.creeLe()),
        dossier.creePar(),
        Timestamp.from(dossier.lastUpdated()),
        dossier.misAJourPar());
    enregistrerVersion(dossier, action);
  }

  @Override
  @Transactional
  public boolean remplacer(Dossier dossier, int versionAttendue, String action) {
    int updated =
        jdbc.update(
            """
            UPDATE dossier.dossier
            SET etat = ?, proprietaires = ?::jsonb, notes = ?, version_id = ?,
                mis_a_jour_le = ?, mis_a_jour_par = ?
            WHERE id = ? AND version_id = ?
            """,
            dossier.etat(),
            json(dossier.proprietaires()),
            dossier.notes(),
            dossier.versionId(),
            Timestamp.from(dossier.lastUpdated()),
            dossier.misAJourPar(),
            dossier.id(),
            versionAttendue);
    if (updated == 1) {
      enregistrerVersion(dossier, action);
      return true;
    }
    return false;
  }

  @Override
  @Transactional
  public void ajouterStatut(UUID dossierId, StatutParcelle statut) {
    jdbc.update(
        """
        INSERT INTO dossier.statut_parcelle
          (id, dossier_id, categorie, libelle, date_effet, source, reference, version_id, cree_le, cree_par)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        statut.id(),
        dossierId,
        statut.categorie(),
        statut.libelle(),
        statut.dateEffet(),
        statut.source(),
        statut.reference(),
        statut.versionId(),
        Timestamp.from(statut.creeLe()),
        statut.creePar());
  }

  @Override
  public List<VersionDossier> historique(UUID dossierId, int offset, int taille) {
    return jdbc.query(
        """
        SELECT version_id, date_version, auteur, action, contenu::text
        FROM dossier.dossier_version WHERE dossier_id = ?
        ORDER BY version_id DESC LIMIT ? OFFSET ?
        """,
        (rs, rowNum) ->
            new VersionDossier(
                rs.getInt("version_id"),
                rs.getTimestamp("date_version").toInstant(),
                rs.getString("auteur"),
                rs.getString("action"),
                rs.getString("contenu")),
        dossierId,
        taille,
        offset);
  }

  @Override
  public long nombreVersions(UUID dossierId) {
    Long count =
        jdbc.queryForObject(
            "SELECT count(*) FROM dossier.dossier_version WHERE dossier_id = ?",
            Long.class,
            dossierId);
    return count == null ? 0 : count;
  }

  private void enregistrerVersion(Dossier dossier, String action) {
    jdbc.update(
        """
        INSERT INTO dossier.dossier_version (dossier_id, version_id, date_version, auteur, action, contenu)
        VALUES (?, ?, ?, ?, ?, ?::jsonb)
        """,
        dossier.id(),
        dossier.versionId(),
        Timestamp.from(dossier.lastUpdated()),
        dossier.misAJourPar(),
        action,
        json(
            new DossierSnapshot(
                dossier.id(),
                dossier.parcelleId(),
                dossier.referenceCadastrale(),
                dossier.etat(),
                dossier.proprietaires(),
                dossier.notes(),
                dossier.statuts(),
                dossier.versionId(),
                dossier.creeLe(),
                dossier.lastUpdated())));
  }

  private Dossier avecStatuts(Dossier dossier) {
    List<StatutParcelle> statuts =
        jdbc.query(
            """
            SELECT id, categorie, libelle, date_effet, source, reference, version_id, cree_le, cree_par
            FROM dossier.statut_parcelle WHERE dossier_id = ? ORDER BY version_id, id
            """,
            (rs, rowNum) ->
                new StatutParcelle(
                    rs.getObject("id", UUID.class),
                    rs.getString("categorie"),
                    rs.getString("libelle"),
                    rs.getDate("date_effet").toLocalDate(),
                    rs.getString("source"),
                    rs.getString("reference"),
                    rs.getInt("version_id"),
                    rs.getTimestamp("cree_le").toInstant(),
                    rs.getString("cree_par")),
            dossier.id());
    return new Dossier(
        dossier.id(),
        dossier.parcelleId(),
        dossier.referenceCadastrale(),
        dossier.etat(),
        dossier.proprietaires(),
        dossier.notes(),
        dossier.versionId(),
        dossier.creeLe(),
        dossier.creePar(),
        dossier.lastUpdated(),
        dossier.misAJourPar(),
        statuts);
  }

  private RowMapper<Dossier> dossierRowMapper() {
    return (rs, rowNum) -> {
      try {
        List<Proprietaire> proprietaires =
            objectMapper.readValue(
                rs.getString("proprietaires"),
                objectMapper
                    .getTypeFactory()
                    .constructCollectionType(List.class, Proprietaire.class));
        return new Dossier(
            rs.getObject("id", UUID.class),
            rs.getObject("parcelle_id", UUID.class),
            rs.getString("reference_cadastrale"),
            rs.getString("etat"),
            proprietaires,
            rs.getString("notes"),
            rs.getInt("version_id"),
            rs.getTimestamp("cree_le").toInstant(),
            rs.getString("cree_par"),
            rs.getTimestamp("mis_a_jour_le").toInstant(),
            rs.getString("mis_a_jour_par"),
            List.of());
      } catch (JacksonException exception) {
        throw new IllegalStateException(
            "Impossible de lire les propriétaires du dossier.", exception);
      }
    };
  }

  private String json(Object value) {
    return objectMapper.writeValueAsString(value);
  }

  public record DossierSnapshot(
      UUID id,
      UUID parcelleId,
      String referenceCadastrale,
      String etat,
      List<Proprietaire> proprietaires,
      String notes,
      List<StatutParcelle> statuts,
      int versionId,
      Instant creeLe,
      Instant lastUpdated) {}
}
