package sn.syscad.dossiers.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BeneficiaireRequest(
    @NotBlank @Size(max = 200) String nom,
    @NotBlank @Pattern(regexp = "PERSONNE_PHYSIQUE|PERSONNE_MORALE") String type) {}
