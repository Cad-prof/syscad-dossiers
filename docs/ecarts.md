# Écarts à la spécification

## Phase 0 — Socle

- Les endpoints métier ne sont pas encore implémentés ; ils sont prévus aux phases 1 et 2.
- Les pièces et le profil de démonstration sont reportés à la phase 3, conformément au plan.
- La base ne contient encore aucune table métier ; Flyway crée uniquement son historique dans le schéma `dossier`.
- Le client de `syscad-traitement` est en place, mais ses erreurs ne seront reliées aux cas d'usage qu'aux phases suivantes.

## Phase 1 — Dossier

- La lecture du dossier et son historique, la création/mise à jour conditionnelle et l'ajout de statut sont implémentés.
- Les pièces jointes et les demandes sont reportées aux phases suivantes.
- La limite des champs `contact` et `quotePart` est une hypothèse de prototype décrite dans l'ADR 001.
