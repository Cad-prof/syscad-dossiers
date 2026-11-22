package sn.syscad.dossiers.api;

import java.util.List;

public record PageResponse<T>(List<T> contenu, int page, int taille, long total) {
  public PageResponse {
    contenu = List.copyOf(contenu);
  }
}
