package sn.syscad.dossiers.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DemandeReattributionRequest(
    @NotNull @Valid DemandeurRequest demandeur,
    @NotBlank @Size(min = 20, max = 2000) String motif,
    @Valid BeneficiaireRequest beneficiaireSouhaite,
    @Size(max = 200) String referenceCadastrale) {}
