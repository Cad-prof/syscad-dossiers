package sn.syscad.dossiers.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DemandeurRequest(
    @NotBlank @Size(max = 200) String nom,
    @NotBlank @Pattern(regexp = "PROPRIETAIRE|MANDATAIRE|AUTRE") String qualite,
    @Size(max = 500) String contact) {}
