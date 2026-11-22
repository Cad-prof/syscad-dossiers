# ADR 001 — Versions et données du dossier

- **Statut :** accepté pour le prototype.
- **Contexte :** l'API doit conserver des versions immuables, permettre les mises à jour conditionnelles et filtrer les champs sensibles par rôle.
- **Décision :** chaque création et modification ajoute une photographie JSONB dans `dossier_version`. Les mises à jour utilisent `version_id` dans la clause `UPDATE`; une version identique ne produit pas d'écriture. Les identifiants de propriétaires sont attribués par le serveur et conservés lors d'une mise à jour sans changement de leur contenu. Les lectures de `AUTORITE_VALIDATION` omettent `notes` et `contact`.
- **Hypothèse documentée :** les longueurs maximales des champs `contact` et `quotePart` sont respectivement de 500 et 100 caractères, faute de limite indiquée dans la spécification.
- **Conséquence :** toute évolution du contenu historisé doit être ajoutée dans une nouvelle version de schéma; les photographies existantes ne sont pas modifiées.
