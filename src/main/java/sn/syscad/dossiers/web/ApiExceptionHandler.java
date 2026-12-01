package sn.syscad.dossiers.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler(ApiException.class)
  public ProblemDetail handleApiException(ApiException exception) {
    return ProblemDetails.create(
        exception.status(),
        exception.status().getReasonPhrase(),
        exception.getMessage(),
        exception.code());
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ProblemDetail handleNotFound(NoResourceFoundException exception) {
    return ProblemDetails.create(
        HttpStatus.NOT_FOUND,
        "Not Found",
        "La ressource demandée est introuvable.",
        "RESSOURCE_INTROUVABLE");
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(MethodArgumentNotValidException exception) {
    return ProblemDetails.create(
        HttpStatus.BAD_REQUEST,
        "Bad Request",
        "Un ou plusieurs champs sont invalides.",
        "REQUETE_INVALIDE");
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadable(HttpMessageNotReadableException exception) {
    return ProblemDetails.create(
        HttpStatus.BAD_REQUEST,
        "Bad Request",
        "Le corps de la requête est invalide.",
        "REQUETE_INVALIDE");
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ProblemDetail handleUploadTooLarge(MaxUploadSizeExceededException exception) {
    return ProblemDetails.create(
        HttpStatus.PAYLOAD_TOO_LARGE,
        "Payload Too Large",
        "La taille maximale d'une pièce est de 5 Mo.",
        "FICHIER_TROP_VOLUMINEUX");
  }
}
