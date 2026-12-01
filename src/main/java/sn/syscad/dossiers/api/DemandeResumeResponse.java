package sn.syscad.dossiers.api;

import java.time.Instant;
import java.util.UUID;

public record DemandeResumeResponse(
    UUID id,
    String numeroSuivi,
    String type,
    String etat,
    Instant deposeeLe,
    Instant miseAJourLe) {}
