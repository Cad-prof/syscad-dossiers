package sn.syscad.dossiers.pieces;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import sn.syscad.dossiers.application.StockagePieces;

@Component
public class StockageLocalPieces implements StockagePieces {
  private final Path repertoire;

  public StockageLocalPieces(@Value("${syscad.storage.directory:./data}") String repertoire) {
    this.repertoire = Path.of(repertoire).toAbsolutePath().normalize();
  }

  @Override
  public void enregistrer(UUID id, String typeMime, byte[] contenu) throws IOException {
    Files.createDirectories(repertoire);
    Path chemin = chemin(id, typeMime);
    try {
      Files.write(chemin, contenu, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    } catch (IOException exception) {
      try {
        Files.deleteIfExists(chemin);
      } catch (IOException nettoyage) {
        exception.addSuppressed(nettoyage);
      }
      throw exception;
    }
  }

  @Override
  public byte[] lire(UUID id, String typeMime) throws IOException {
    return Files.readAllBytes(chemin(id, typeMime));
  }

  @Override
  public void supprimer(UUID id, String typeMime) throws IOException {
    Files.deleteIfExists(chemin(id, typeMime));
  }

  private Path chemin(UUID id, String typeMime) {
    String extension =
        switch (typeMime) {
          case "application/pdf" -> ".pdf";
          case "image/png" -> ".png";
          case "image/jpeg" -> ".jpg";
          default -> throw new IllegalArgumentException("Type MIME de pièce non supporté.");
        };
    return repertoire.resolve(id + extension);
  }
}
