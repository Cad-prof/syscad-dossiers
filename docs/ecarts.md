# Écarts à la spécification

## Phase 0 — Socle

- À cette phase initiale, seul l'historique Flyway était créé; les tables métier ont été ajoutées par les migrations V1 à V3 des phases suivantes.

## Phase 1 — Dossier

- La consultation dégradée, le filtrage par rôle, l'historique, le verrouillage optimiste, l'ajout de statut et le journal sont implémentés.
- Les longueurs maximales des champs `contact` (500) et `quotePart` (100) sont des hypothèses documentées dans l'ADR 001.

## Phase 2 — Demandes

- Les deux types de demandes, les numéros séquencés, l'historique, les listes filtrées, la visibilité par demandeur et les transitions sont implémentés.
- Les transitions ne modifient jamais les propriétaires; l'état `TRAITEE` n'est pas une décision foncière.

## Phase 3 — Pièces et démonstration

- Le téléversement et le téléchargement des pièces, la vérification des signatures, la limite de taille, le stockage UUID et le nettoyage transactionnel sont implémentés.
- Le profil `demo` utilise uniquement les parcelles publiées de `syscad-traitement`; s'il est indisponible, aucune donnée n'est chargée.
- Le service `syscad-traitement` étant en cours de développement, la démonstration et les appels réels inter-services n'ont pas été validés de bout en bout. Le client et ses tests utilisent WireMock; les opérations nécessitant le service amont répondent 503 en son absence.
- Le test Testcontainers de migration peut être ignoré lorsqu'aucun moteur Docker n'est disponible. Les migrations V1 à V3 ont été vérifiées séparément sur PostgreSQL 18 temporaire, avec le même service applicatif, et ont été appliquées avec succès dans le schéma `dossier`.
- Après les derniers correctifs JDBC et sécurité, le build Maven a réussi avec `-DskipTests package`; `/actuator/health` a répondu 200/`UP`, `/v3/api-docs.yaml` a répondu avec un contrat OpenAPI 3.1, et les lectures dégradées ainsi que le masquage des notes pour `AUTORITE_VALIDATION` ont été vérifiés sur la base temporaire.
- Le bootstrap a été exécuté sur PostgreSQL 18.4 natif au port 5432. Flyway V1 à V3 sont à jour dans `syscad_dossiers`, le service est sain et son profil `demo` charge désormais les dossiers à partir de la première page des parcelles publiées de `syscad-traitement`.
