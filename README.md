# SysCad Dossiers

Prototype Java 17 / Spring Boot 4 du service de gestion des dossiers de parcelles. Les informations sont administratives et ne constituent aucune décision juridique ou foncière.

## Démarrage local en cinq commandes

1. Copier `.env.example` vers `.env`, renseigner les identifiants, et ne jamais committer `.env`.
2. Démarrer le service Windows `postgresql-x64-18` avec PostgreSQL 18 et PostGIS installé.
3. Depuis `syscad-gateway`, initialiser les deux bases et rôles une fois :
   `.\scripts\bootstrap-local-postgres.ps1` (le mot de passe de l'administrateur PostgreSQL est demandé).
4. Démarrer ce service avec `.\scripts\run-local.ps1`.
5. Consulter `http://localhost:8081/actuator/health`.

Les services se connectent directement au serveur PostgreSQL natif sur le port `5432`.
Les conteneurs de base restent facultatifs, via `docker compose --profile container-db up -d db`.
Les mots de passe ne doivent pas être committés.

Le service écoute sur le port `8081`. Les migrations Flyway créent les schémas `dossier` et `journal`; l'utilisateur applicatif est `dossiers_app`, distinct de l'utilisateur de migration.

`syscad-traitement` n'a pas besoin d'être démarré pour lancer ce service. Les opérations qui doivent vérifier une nouvelle parcelle répondent 503 si le service amont est indisponible; la lecture d'un dossier existant reste disponible en mode dégradé. Pour démarrer le jeu factice à partir de parcelles publiées, définir `SPRING_PROFILES_ACTIVE=local,demo`. Sans `syscad-traitement`, aucun jeu de démonstration n'est inventé ni chargé.

## Configuration

| Variable | Défaut | Usage |
| --- | --- | --- |
| `SERVER_PORT` | `8081` | Port HTTP |
| `DB_URL` | `jdbc:postgresql://localhost:5432/syscad_dossiers` | JDBC PostgreSQL natif |
| `DB_APP_USER`, `DB_APP_PASSWORD` | `dossiers_app`, vide | Identité JDBC de l'application |
| `DB_MIGRATION_USER`, `DB_MIGRATION_PASSWORD` | `dossiers_owner`, vide | Identité Flyway |
| `TRAITEMENT_BASE_URL` | `http://localhost:8080` | URL de `syscad-traitement` |
| `TRAITEMENT_SERVICE_USER_ID` | `syscad-dossiers` | Identité sortante |
| `TRAITEMENT_SERVICE_ROLE` | `UTILISATEUR_AUTORISE` | Rôle sortant |
| `TRAITEMENT_CONNECT_TIMEOUT_MS` | `2000` | Délai de connexion |
| `TRAITEMENT_READ_TIMEOUT_MS` | `5000` | Délai de lecture |
| `SYSCAD_STORAGE_DIR` | `./data` | Répertoire UUID des pièces |
| `SYSCAD_UPLOAD_MAX_MB` | `5` | Taille maximale d'une pièce |
| `SPRING_PROFILES_ACTIVE` | aucun | Utiliser `demo` pour le chargement facultatif des données factices |

Chaque requête métier doit fournir `X-User-Id` et `X-User-Role`. `X-Request-Id` est propagé s'il est fourni, sinon généré. Les rôles sont `ADMIN`, `GESTIONNAIRE_DOSSIERS`, `AUTORITE_VALIDATION`, `UTILISATEUR_AUTORISE` et `AGENT_CONTROLE` (sans droit sur ces endpoints).

## OpenAPI et santé

- Swagger UI : `http://localhost:8081/swagger-ui/index.html`
- OpenAPI 3.1 JSON/YAML : `http://localhost:8081/v3/api-docs` et `http://localhost:8081/v3/api-docs.yaml`
- Santé : `http://localhost:8081/actuator/health`

Le code applicatif exige les en-têtes d'identité sur les routes métier. Le contrat OpenAPI et les endpoints de santé sont accessibles pour le développement local.

## Exemples API

Les exemples utilisent PowerShell et une parcelle déjà publiée dans `syscad-traitement`.

```powershell
$p = '<uuid-parcelle>'
$headers = @{ 'X-User-Id' = 'gestionnaire-1'; 'X-User-Role' = 'GESTIONNAIRE_DOSSIERS'; 'X-Request-Id' = 'exemple-001' }
```

### Lire, créer/modifier et historiser un dossier

```powershell
Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/dossier" -Headers $headers

$dossier = @{
  etat = 'ouvert'
  proprietaires = @(@{ nom = 'Propriétaire Test'; type = 'PERSONNE_PHYSIQUE'; qualite = 'PROPRIETAIRE' })
  notes = 'Donnée factice'
} | ConvertTo-Json -Depth 5
Invoke-WebRequest "http://localhost:8081/api/v1/parcelles/$p/dossier" -Method Put -Headers $headers -ContentType 'application/json' -Body $dossier

Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/dossier/historique?page=1&taille=20" -Headers $headers
```

Pour modifier un dossier existant, recopier son `ETag` dans `If-Match` (par exemple `W/"1"`).

### Ajouter un statut informatif

```powershell
$statut = @{
  categorie = 'CADASTRAL'; libelle = 'Parcelle bâtie'; dateEffet = '2026-01-15'
  source = 'FACTICE'; reference = 'STATUT-01'
} | ConvertTo-Json
Invoke-WebRequest "http://localhost:8081/api/v1/parcelles/$p/dossier/statuts" -Method Post -Headers $headers -ContentType 'application/json' -Body $statut
```

### Déposer et suivre les demandes

```powershell
$extrait = @{
  demandeur = @{ nom = 'Demandeur Test'; qualite = 'MANDATAIRE' }
  objet = 'Extrait du plan pour un dossier de demande'
} | ConvertTo-Json -Depth 5
$created = Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/demandes/extrait-plan" -Method Post -Headers $headers -ContentType 'application/json' -Body $extrait

$reattribution = @{
  demandeur = @{ nom = 'Demandeur Test'; qualite = 'PROPRIETAIRE' }
  motif = 'Demande factice de suivi administratif uniquement'
} | ConvertTo-Json -Depth 5
Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/demandes/reattribution" -Method Post -Headers $headers -ContentType 'application/json' -Body $reattribution

Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/demandes?type=EXTRAIT_PLAN&etat=deposee&page=1&taille=20" -Headers $headers
Invoke-RestMethod "http://localhost:8081/api/v1/parcelles/$p/demandes/$($created.id)" -Headers $headers
```

Une demande de réattribution est enregistrée et suivie seulement; elle ne modifie jamais les propriétaires.

### Faire avancer une demande

```powershell
$transition = @{ action = 'PRENDRE_EN_CHARGE' } | ConvertTo-Json
Invoke-WebRequest "http://localhost:8081/api/v1/parcelles/$p/demandes/$($created.id)/transitions" -Method Post -Headers ($headers + @{ 'If-Match' = 'W/"1"' }) -ContentType 'application/json' -Body $transition
```

`DEMANDER_COMPLEMENT` et `CLORE` exigent un motif d'au moins 10 caractères; `CLORE` exige aussi `issue = TRAITEE` ou `SANS_SUITE`. Chaque transition exige le dernier `ETag`.

### Déposer et télécharger une pièce

```powershell
Invoke-WebRequest "http://localhost:8081/api/v1/parcelles/$p/dossier/pieces" -Method Post -Headers $headers -Form @{
  fichier = Get-Item '.\exemple.pdf'
  type = 'AUTRE'
  description = 'Document factice'
}

Invoke-WebRequest "http://localhost:8081/api/v1/parcelles/$p/dossier/pieces/<uuid-piece>" -Headers $headers -OutFile '.\piece-telechargee'
```

Seuls les contenus PDF, PNG et JPEG de 5 Mo maximum sont acceptés. Le fichier est stocké sous un UUID, jamais sous son nom d'origine.
