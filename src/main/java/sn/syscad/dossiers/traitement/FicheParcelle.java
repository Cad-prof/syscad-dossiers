package sn.syscad.dossiers.traitement;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FicheParcelle(UUID id, String referenceCadastrale, String commune, String statut) {}
