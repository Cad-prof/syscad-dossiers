package sn.syscad.dossiers.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DemandeExtraitRequest(
    @NotNull @Valid DemandeurRequest demandeur,
    @NotBlank @Size(min = 10, max = 500) String objet,
    @Size(max = 200) String referenceCadastrale) {}
