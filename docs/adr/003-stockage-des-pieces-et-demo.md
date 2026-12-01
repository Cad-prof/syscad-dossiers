# ADR 003 — Pièces locales et données de démonstration

- **Statut :** accepté pour le prototype.
- **Contexte :** les pièces sont optionnelles et le jeu de démonstration doit rester fondé sur les seules parcelles publiées de `syscad-traitement`.
- **Décision :** les octets sont stockés localement sous un UUID généré, dans `SYSCAD_STORAGE_DIR`; le type MIME est identifié par signature PDF/PNG/JPEG et la taille est limitée à 5 Mo. Les métadonnées sont insérées dans PostgreSQL dans la transaction de dépôt; un rollback supprime le fichier.
- **Décision de démonstration :** le profil `demo` interroge `syscad-traitement`, n'invente aucune parcelle et ne charge rien si l'appel amont est indisponible.
- **Conséquence :** l'exploitation réelle devra fournir un volume persistant et définir une stratégie de sauvegarde; le stockage cloud est hors prototype.
