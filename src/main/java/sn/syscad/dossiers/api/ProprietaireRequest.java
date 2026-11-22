package sn.syscad.dossiers.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProprietaireRequest(
    @NotBlank @Size(max = 200) String nom,
    @NotBlank @Pattern(regexp = "PERSONNE_PHYSIQUE|PERSONNE_MORALE") String type,
    @NotBlank @Pattern(regexp = "PROPRIETAIRE|COPROPRIETAIRE|USUFRUITIER|AUTRE") String qualite,
    @Size(max = 100) String quotePart,
    @Size(max = 500) String contact) {}
