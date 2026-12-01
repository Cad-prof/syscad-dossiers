package sn.syscad.dossiers.traitement;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PageParcelles(
    List<ParcelleResume> contenu, int page, int taille, long totalElements) {}
