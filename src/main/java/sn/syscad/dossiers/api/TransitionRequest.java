package sn.syscad.dossiers.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TransitionRequest(
    @NotBlank @Pattern(regexp = "PRENDRE_EN_CHARGE|DEMANDER_COMPLEMENT|REPRENDRE|CLORE|ARCHIVER")
        String action,
    @Pattern(regexp = "TRAITEE|SANS_SUITE") String issue,
    @Size(max = 2000) String motif) {}
