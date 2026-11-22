package sn.syscad.dossiers.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StatutParcelle(
    UUID id,
    String categorie,
    String libelle,
    LocalDate dateEffet,
    String source,
    String reference,
    int versionId,
    Instant creeLe,
    String creePar) {}
