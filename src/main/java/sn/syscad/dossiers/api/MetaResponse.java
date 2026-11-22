package sn.syscad.dossiers.api;

import java.time.Instant;

public record MetaResponse(int versionId, Instant lastUpdated) {}
