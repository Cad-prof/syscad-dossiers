package sn.syscad.dossiers.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PutDossierRequest(
    @NotBlank @Pattern(regexp = "ouvert|archive") String etat,
    @NotNull @Size(max = 50) List<@NotNull @Valid ProprietaireRequest> proprietaires,
    @Size(max = 2000) String notes) {}
