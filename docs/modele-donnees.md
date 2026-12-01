# Modèle de données

La base PostgreSQL `syscad_dossiers` est indépendante de `syscad-traitement`. Les migrations versionnées Flyway créent les tables dans les schémas `dossier` et `journal`. Les UUID `parcelle_id` sont des références logiques vers le service de traitement : aucune clé étrangère inter-service ni géométrie n'est stockée.

## Phase 1 — Dossiers

| Table | Rôle et contraintes |
| --- | --- |
| `dossier.dossier` | État courant d'un dossier, unique par parcelle. `proprietaires` est un JSONB. L'état est `ouvert` ou `archive`; `version_id` commence à 1. |
| `dossier.dossier_version` | Photographie JSONB immuable à chaque création ou changement. Clé primaire `(dossier_id, version_id)`, lecture/insertion applicatives uniquement. |
| `dossier.statut_parcelle` | Statuts informatifs en ajout seul, liés au dossier. Un ajout produit la version suivante du dossier. |
| `journal.operation` | Journal append-only de l'auteur, son rôle, l'objet, l'action et `X-Request-Id`; aucun nom ni contact métier n'y est copié. |

Les mises à jour du dossier emploient `UPDATE ... WHERE id = ? AND version_id = ?`. La ligne courante, sa photographie et le journal sont écrits dans la même transaction.

## Phase 2 — Demandes

| Table | Rôle et contraintes |
| --- | --- |
| `dossier.demande` | État courant des demandes, rattaché à un dossier, numéro de suivi unique, types et états contraints. |
| `dossier.demande_version` | Photographie JSONB immuable à chaque création ou transition; modification et suppression sont interdites au rôle applicatif. |
| `dossier.seq_extrait_plan`, `dossier.seq_reattribution` | Séquences de numéros EXT et REA, non réinitialisées annuellement. |

Des index couvrent la liste par parcelle/état, le demandeur et le type/état. Les transitions et leurs photographies sont transactionnelles.

## Phase 3 — Pièces

| Table | Rôle et contraintes |
| --- | --- |
| `dossier.piece` | Métadonnées de pièces liées au dossier et éventuellement à une demande. Type MIME autorisé, taille entre 1 octet et 5 Mo. |

Le contenu est stocké hors base sous un nom UUID généré; aucun chemin n'est dérivé du nom de fichier reçu. Voir [ADR 003](./adr/003-stockage-des-pieces-et-demo.md) pour les limites du stockage local.
