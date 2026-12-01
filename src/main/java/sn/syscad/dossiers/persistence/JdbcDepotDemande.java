package sn.syscad.dossiers.persistence;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sn.syscad.dossiers.application.DepotDemande;
import sn.syscad.dossiers.domain.BeneficiaireSouhaite;
import sn.syscad.dossiers.domain.Demande;
import sn.syscad.dossiers.domain.Demandeur;
import sn.syscad.dossiers.domain.HistoriqueDemande;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Repository
public class JdbcDepotDemande implements DepotDemande {
  private final JdbcTemplate jdbc;
  private final ObjectMapper objectMapper;

  public JdbcDepotDemande(JdbcTemplate jdbc, ObjectMapper objectMapper) {
    this.jdbc = jdbc;
    this.objectMapper = objectMapper;
  }

  @Override
  public String prochainNumero(String type, int annee) {
    String sequence =
        switch (type) {
          case "EXTRAIT_PLAN" -> "seq_extrait_plan";
          case "REATTRIBUTION" -> "seq_reattribution";
          default -> throw new IllegalArgumentException("Type de demande inconnu.");
        };
    Long value = jdbc.queryForObject("SELECT nextval('dossier." + sequence + "')", Long.class);
    String prefix = type.equals("EXTRAIT_PLAN") ? "EXT" : "REA";
    return "%s-%04d-%06d".formatted(prefix, annee, value);
  }

  @Override
  @Transactional
  public void creer(Demande demande) {
    jdbc.update(
        """
        INSERT INTO dossier.demande
          (id, dossier_id, parcelle_id, reference_cadastrale, numero_suivi, type, etat,
           cree_par, cree_le, mis_a_jour_le, version_id, demandeur, objet, motif,
           beneficiaire_souhaite, issue)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?::jsonb, ?)
        """,
        demande.id(),
        demande.dossierId(),
        demande.parcelleId(),
        demande.referenceCadastrale(),
        demande.numeroSuivi(),
        demande.type(),
        demande.etat(),
        demande.creePar(),
        Timestamp.from(demande.creeLe()),
        Timestamp.from(demande.lastUpdated()),
        demande.versionId(),
        json(demande.demandeur()),
        demande.objet(),
        demande.motif(),
        demande.beneficiaireSouhaite() == null ? null : json(demande.beneficiaireSouhaite()),
        demande.issue());
    enregistrerVersion(demande, "CREATION", null);
  }

  @Override
  public Optional<Demande> trouver(UUID demandeId, UUID parcelleId) {
    return jdbc
        .query(
            """
            SELECT d.id, d.dossier_id, d.parcelle_id, d.reference_cadastrale, d.numero_suivi,
                   d.type, d.etat, d.demandeur::text, d.objet, d.motif,
                   d.beneficiaire_souhaite::text, d.issue, d.cree_le, d.cree_par,
                   d.version_id, d.mis_a_jour_le
            FROM dossier.demande d WHERE d.id = ? AND d.parcelle_id = ?
            """,
            rowMapper(),
            demandeId,
            parcelleId)
        .stream()
        .findFirst()
        .map(this::avecHistorique);
  }

  @Override
  public List<Demande> lister(
      UUID parcelleId,
      String type,
      String etat,
      LocalDate depuis,
      String creePar,
      int offset,
      int taille) {
    var sql =
        new StringBuilder(
            """
        SELECT d.id, d.dossier_id, d.parcelle_id, d.reference_cadastrale, d.numero_suivi,
               d.type, d.etat, d.demandeur::text, d.objet, d.motif,
               d.beneficiaire_souhaite::text, d.issue, d.cree_le, d.cree_par,
               d.version_id, d.mis_a_jour_le
        FROM dossier.demande d WHERE d.parcelle_id = ?
        """);
    var args = new ArrayList<>();
    args.add(parcelleId);
    ajouterFiltre(sql, args, "d.type", type);
    ajouterFiltre(sql, args, "d.etat", etat);
    if (depuis != null) {
      sql.append(" AND d.cree_le >= ?::date");
      args.add(depuis);
    }
    ajouterFiltre(sql, args, "d.cree_par", creePar);
    sql.append(" ORDER BY d.cree_le DESC, d.id DESC LIMIT ? OFFSET ?");
    args.add(taille);
    args.add(offset);
    return jdbc.query(sql.toString(), rowMapper(), args.toArray());
  }

  @Override
  public List<Demande> listerPourDossier(UUID parcelleId) {
    return jdbc.query(
        """
        SELECT d.id, d.dossier_id, d.parcelle_id, d.reference_cadastrale, d.numero_suivi,
               d.type, d.etat, d.demandeur::text, d.objet, d.motif,
               d.beneficiaire_souhaite::text, d.issue, d.cree_le, d.cree_par,
               d.version_id, d.mis_a_jour_le
        FROM dossier.demande d WHERE d.parcelle_id = ?
        ORDER BY d.cree_le DESC, d.id DESC
        """,
        rowMapper(),
        parcelleId);
  }

  @Override
  public long compter(UUID parcelleId, String type, String etat, LocalDate depuis, String creePar) {
    var sql = new StringBuilder("SELECT count(*) FROM dossier.demande d WHERE d.parcelle_id = ?");
    var args = new ArrayList<>();
    args.add(parcelleId);
    ajouterFiltre(sql, args, "d.type", type);
    ajouterFiltre(sql, args, "d.etat", etat);
    if (depuis != null) {
      sql.append(" AND d.cree_le >= ?::date");
      args.add(depuis);
    }
    ajouterFiltre(sql, args, "d.cree_par", creePar);
    Long count = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
    return count == null ? 0 : count;
  }

  @Override
  @Transactional
  public boolean remplacer(Demande demande, int versionAttendue, String action, String motif) {
    int updated =
        jdbc.update(
            """
            UPDATE dossier.demande
            SET etat = ?, issue = ?, version_id = ?, mis_a_jour_le = ?
            WHERE id = ? AND version_id = ?
            """,
            demande.etat(),
            demande.issue(),
            demande.versionId(),
            Timestamp.from(demande.lastUpdated()),
            demande.id(),
            versionAttendue);
    if (updated != 1) {
      return false;
    }
    enregistrerVersion(demande, action, motif);
    return true;
  }

  private void enregistrerVersion(Demande demande, String action, String motif) {
    jdbc.update(
        """
        INSERT INTO dossier.demande_version
          (demande_id, version_id, date_version, auteur, action, motif, contenu)
        VALUES (?, ?, ?, ?, ?, ?, ?::jsonb)
        """,
        demande.id(),
        demande.versionId(),
        Timestamp.from(demande.lastUpdated()),
        demande.historique().isEmpty()
            ? demande.creePar()
            : demande.historique().get(demande.historique().size() - 1).auteur(),
        action,
        motif,
        json(demande));
  }

  private Demande avecHistorique(Demande demande) {
    List<HistoriqueDemande> historique =
        jdbc.query(
            """
            SELECT version_id, date_version, auteur, action, motif, contenu->>'etat' AS etat,
                   lag(contenu->>'etat') OVER (ORDER BY version_id) AS etat_precedent
            FROM dossier.demande_version WHERE demande_id = ? ORDER BY version_id
            """,
            (rs, rowNum) ->
                new HistoriqueDemande(
                    rs.getInt("version_id"),
                    rs.getTimestamp("date_version").toInstant(),
                    rs.getString("auteur"),
                    rs.getString("action"),
                    rs.getString("etat_precedent"),
                    rs.getString("etat"),
                    rs.getString("motif")),
            demande.id());
    return new Demande(
        demande.id(),
        demande.dossierId(),
        demande.parcelleId(),
        demande.referenceCadastrale(),
        demande.numeroSuivi(),
        demande.type(),
        demande.etat(),
        demande.demandeur(),
        demande.objet(),
        demande.motif(),
        demande.beneficiaireSouhaite(),
        demande.issue(),
        demande.creeLe(),
        demande.creePar(),
        demande.versionId(),
        demande.lastUpdated(),
        historique);
  }

  private RowMapper<Demande> rowMapper() {
    return (rs, rowNum) -> {
      Demandeur demandeur = lire(rs.getString("demandeur"), Demandeur.class);
      String beneficiaireJson = rs.getString("beneficiaire_souhaite");
      BeneficiaireSouhaite beneficiaire =
          beneficiaireJson == null ? null : lire(beneficiaireJson, BeneficiaireSouhaite.class);
      return new Demande(
          rs.getObject("id", UUID.class),
          rs.getObject("dossier_id", UUID.class),
          rs.getObject("parcelle_id", UUID.class),
          rs.getString("reference_cadastrale"),
          rs.getString("numero_suivi"),
          rs.getString("type"),
          rs.getString("etat"),
          demandeur,
          rs.getString("objet"),
          rs.getString("motif"),
          beneficiaire,
          rs.getString("issue"),
          rs.getTimestamp("cree_le").toInstant(),
          rs.getString("cree_par"),
          rs.getInt("version_id"),
          rs.getTimestamp("mis_a_jour_le").toInstant(),
          List.of());
    };
  }

  private Demande lireDemande(String json) {
    return lire(json, Demande.class);
  }

  private <T> T lire(String json, Class<T> type) {
    try {
      return objectMapper.readValue(json, type);
    } catch (JacksonException exception) {
      throw new IllegalStateException("Impossible de lire la demande.", exception);
    }
  }

  private String json(Object value) {
    return objectMapper.writeValueAsString(value);
  }

  private void ajouterFiltre(StringBuilder sql, List<Object> args, String colonne, String valeur) {
    if (valeur != null) {
      sql.append(" AND ").append(colonne).append(" = ?");
      args.add(valeur);
    }
  }
}
