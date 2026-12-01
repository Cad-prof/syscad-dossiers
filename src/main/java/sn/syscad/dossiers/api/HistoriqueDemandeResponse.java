package sn.syscad.dossiers.api;

import java.time.Instant;

public record HistoriqueDemandeResponse(
    int versionId,
    Instant date,
    String auteur,
    String action,
    String de,
    String vers,
    String motif) {}
