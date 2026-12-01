package sn.syscad.dossiers.domain;

import java.time.Instant;
import java.util.UUID;

public record Piece(
    UUID id,
    UUID dossierId,
    UUID demandeId,
    String nomOriginal,
    String typeMime,
    long taille,
    String sha256,
    String type,
    String description,
    Instant deposeLe,
    String deposePar) {}
