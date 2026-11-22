package sn.syscad.dossiers.domain;

import java.util.UUID;

public record Proprietaire(
    UUID id, String nom, String type, String qualite, String quotePart, String contact) {}
