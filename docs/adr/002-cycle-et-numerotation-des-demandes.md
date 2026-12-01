# ADR 002 — Cycle et numérotation des demandes

- **Statut :** accepté pour le prototype.
- **Contexte :** les demandes doivent être suivies sans exécuter de décision foncière, avec historique immuable et numéros lisibles.
- **Décision :** les transitions sont limitées à la table de la spécification et implémentées dans le domaine. Les séquences PostgreSQL distinctes `seq_extrait_plan` et `seq_reattribution` produisent les numéros `EXT-AAAA-NNNNNN` et `REA-AAAA-NNNNNN`; elles ne sont jamais remises à zéro par année.
- **Décision de persistance :** les états courants sont filtrables par colonnes dédiées; chaque création et transition enregistre une photographie JSONB dans `demande_version`. Les créations de demande et de dossier implicite, le journal et les versions partagent une transaction.
- **Conséquence :** une demande de réattribution ne modifie ni les propriétaires du dossier ni aucune donnée de `syscad-traitement`.
