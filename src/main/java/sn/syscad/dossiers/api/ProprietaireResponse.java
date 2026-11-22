package sn.syscad.dossiers.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProprietaireResponse(
    UUID id, String nom, String type, String qualite, String quotePart, String contact) {}
