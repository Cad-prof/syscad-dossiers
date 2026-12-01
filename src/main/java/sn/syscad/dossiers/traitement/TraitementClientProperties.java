package sn.syscad.dossiers.traitement;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("syscad.traitement")
public record TraitementClientProperties(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {}
