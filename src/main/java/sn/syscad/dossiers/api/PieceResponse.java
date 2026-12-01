package sn.syscad.dossiers.api;

import java.time.Instant;
import java.util.UUID;

public record PieceResponse(
    UUID id,
    String nomOriginal,
    String typeMime,
    long taille,
    String sha256,
    String type,
    String description,
    Instant deposeLe,
    String deposePar) {}
