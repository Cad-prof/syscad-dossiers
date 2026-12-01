package sn.syscad.dossiers.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
  @Bean
  OpenAPI syscadDossiersOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("SysCad — API de gestion des dossiers")
                .version("0.1.0")
                .description(
                    "API administrative de suivi des dossiers de parcelles. Les informations ne constituent aucune décision juridique ou foncière."))
        .components(
            new Components()
                .addSecuritySchemes(
                    "userId",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-User-Id"))
                .addSecuritySchemes(
                    "userRole",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-User-Role")))
        .addSecurityItem(new SecurityRequirement().addList("userId").addList("userRole"));
  }
}
