package sn.syscad.dossiers.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StatutResponse(
    UUID id,
    String categorie,
    String libelle,
    LocalDate dateEffet,
    String source,
    String reference,
    int versionId,
    Instant creeLe,
    String creePar) {}
