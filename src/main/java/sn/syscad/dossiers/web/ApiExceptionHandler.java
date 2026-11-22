package sn.syscad.dossiers.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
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
}
