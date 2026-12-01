package sn.syscad.dossiers.domain;

import java.time.Instant;

public record HistoriqueDemande(
    int versionId,
    Instant date,
    String auteur,
    String action,
    String de,
    String vers,
    String motif) {}
