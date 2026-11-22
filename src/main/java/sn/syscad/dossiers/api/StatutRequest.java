package sn.syscad.dossiers.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record StatutRequest(
    @NotBlank @Pattern(regexp = "CADASTRAL|JURIDIQUE") String categorie,
    @NotBlank @Size(max = 200) String libelle,
    @NotNull LocalDate dateEffet,
    @NotBlank @Size(max = 200) String source,
    @Size(max = 200) String reference) {}
