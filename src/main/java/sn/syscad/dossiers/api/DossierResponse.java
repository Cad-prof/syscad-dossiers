package sn.syscad.dossiers.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

public record DossierResponse(
    UUID id,
    UUID parcelleId,
    String referenceCadastrale,
    String etat,
    ParcelleResponse parcelle,
    List<ProprietaireResponse> proprietaires,
    List<StatutResponse> statuts,
    List<DemandeResumeResponse> demandes,
    List<PieceResponse> pieces,
    @JsonInclude(JsonInclude.Include.NON_NULL) String notes,
    MetaResponse meta,
    List<String> avertissements,
    String avertissement) {}
