package sn.syscad.dossiers.web;

import java.net.URI;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

public final class ProblemDetails {
  private ProblemDetails() {}

  public static ProblemDetail create(
      HttpStatusCode status, String title, String detail, String code) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(URI.create("about:blank"));
    problem.setTitle(title);
    problem.setProperty("code", code);
    return problem;
  }
}
