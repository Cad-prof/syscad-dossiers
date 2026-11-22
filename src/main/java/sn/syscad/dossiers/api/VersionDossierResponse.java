package sn.syscad.dossiers.api;

import java.time.Instant;

public record VersionDossierResponse(
    int versionId, Instant date, String auteur, String action, DossierResponse contenu) {}
