# Spécification de l'API métier — Service de gestion des dossiers de parcelles (prototype)

Projet SysCad · Version 0.1 · 12 novembre 2026 · Statut : proposition à valider

## 1. Objet et périmètre

Ce document spécifie l'API métier du **second microservice** de SysCad, `syscad-dossiers`. Il gère les parcelles **de manière individuelle** : le dossier d'une parcelle (propriétaires, statuts, pièces) et deux démarches administratives encadrées, la **demande d'extrait de plan cadastral** et la **demande de réattribution**. Le premier microservice, `syscad-traitement`, gère les données cadastrales en gros (imports, contrôles, validation, publication, couches, exports) et reste la **source des données cadastrales validées**.

C'est un **prototype** alimenté par des données factices. Il a sa **propre base de données** et partage la **même API Gateway** que `syscad-traitement`. Il interroge `syscad-traitement` (recherche et fiche parcelle) et n'est jamais interrogé par lui.

**Ce que le service ne fait pas** (dump du projet, section 3.3) : il ne vend, n'achète, n'attribue et ne transfère aucun terrain ; il ne décide d'aucun droit de propriété ; il ne rend aucune décision juridique ou foncière. Suivre une demande de réattribution **n'attribue rien**. Aucune démarche autre que les deux ci-dessus n'est ajoutée.

| Endpoint | Origine | Rôle dans ce service |
| --- | --- | --- |
| `GET /api/v1/parcelles/{id}/dossier` | Dump | Consulter le dossier d'une parcelle |
| `POST /api/v1/parcelles/{id}/demandes/extrait-plan` | Dump | Déposer une demande d'extrait de plan |
| `POST /api/v1/parcelles/{id}/demandes/reattribution` | Dump | Déposer une demande de réattribution |
| `PUT /api/v1/parcelles/{id}/dossier` | Complément | Créer ou modifier le dossier |
| `GET /api/v1/parcelles/{id}/dossier/historique` | Complément | Versions successives du dossier |
| `POST /api/v1/parcelles/{id}/dossier/statuts` | Complément | Ajouter un statut informatif |
| `GET /api/v1/parcelles/{id}/demandes` | Complément | Lister les demandes d'une parcelle |
| `GET /api/v1/parcelles/{id}/demandes/{demandeId}` | Complément | Suivre une demande |
| `POST /api/v1/parcelles/{id}/demandes/{demandeId}/transitions` | Complément | Faire avancer une demande |
| `POST /api/v1/parcelles/{id}/dossier/pieces` et `GET .../pieces/{pieceId}` | Complément, optionnel | Pièces du dossier (décision DD6) |

Le dump ne définit que les trois premiers endpoints. Les « compléments » sont le minimum nécessaire pour **gérer** un dossier et **suivre** une demande, deux besoins du dump (sections 3.2 et 4.2). Tous les chemins restent sous `/dossier` et `/demandes`, déjà routés par la gateway vers ce service.

**Hors prototype :** liste transversale des demandes toutes parcelles confondues (décision DD7), génération du fichier d'extrait de plan (DD8), notifications, paiement, signature.

## 2. Ce que le service reprend de fhir-server

Le dépôt `microsoft/fhir-server` est une **inspiration d'architecture**, comme data.gouv.fr pour le premier service. Aucun modèle de données FHIR, aucun format FHIR, aucun code n'est repris.

| Principe de fhir-server | Adaptation dans `syscad-dossiers` |
| --- | --- |
| Couches séparées : hébergement, API REST, logique métier, persistance | Architecture hexagonale : adaptateurs web, cas d'usage, domaine, ports de persistance |
| Persistance interchangeable derrière une interface | Port `DepotDossier` et `DepotDemande`, adaptateur PostgreSQL |
| Ressources identifiées, avec version et date de dernière modification | `Dossier` et `Demande` portent `id`, `versionId`, `lastUpdated` |
| Lecture, création, mise à jour, historique, recherche comme interactions | `GET`, `PUT` / `POST`, `.../historique`, `GET .../demandes` avec filtres |
| Chaque modification crée une version immuable, lisible dans l'historique | Table courante plus table de versions en ajout seul |
| Verrouillage optimiste : `ETag` et `If-Match` | Mises à jour conditionnelles : 428 sans `If-Match`, 412 si la version a changé |
| Pas de nouvelle version si le contenu est identique | Même règle pour `PUT` du dossier |
| Erreurs structurées (`OperationOutcome`) | `application/problem+json` avec code stable |
| Droits par rôle appliqués globalement à l'API | Matrice rôle / action, refus par défaut |
| Traçabilité des accès (`AuditEvent`) | Journal d'opérations en ajout seul, consultations comprises |

**Non retenu pour le prototype :** formats et profils FHIR, recherche chaînée, mises à jour conditionnelles par critère, transactions par lot, export en masse, SMART on FHIR, Cosmos DB. Aucun registre générique de paramètres de recherche n'est construit : les filtres sont écrits explicitement.

## 3. Conventions générales

Elles sont **identiques à celles de `syscad-traitement`** (spécification, section 3).

- **Base :** `/api/v1`. JSON UTF-8 sauf pièces (multipart et fichier). Champs en camelCase ASCII. Identifiants UUID. Dates ISO 8601 UTC.
- **Pagination :** `page` (à partir de 1, défaut 1), `taille` (défaut 20, maximum 100). Enveloppe : `contenu`, `page`, `taille`, `total`. Tri déterministe.
- **Erreurs :** `application/problem+json` (RFC 9457) avec `type`, `title`, `status`, `detail`, `code`. Codes HTTP : 400, 401, 403, 404, 409 (état incompatible), 412 (version obsolète), 413, 415, 422, 428 (`If-Match` manquant), 500, 503 (service amont indisponible).
- **Traçabilité :** `X-Request-Id` repris dans les réponses, les journaux et les appels vers `syscad-traitement`.
- **Identité (prototype) :** en-têtes `X-User-Id` et `X-User-Role` injectés plus tard par la gateway, fournis à la main pendant le prototype. En-tête absent ou rôle inconnu : 401 ou 403.
- **Versions et `ETag` :** toute réponse portant un `Dossier` ou une `Demande` contient l'en-tête `ETag: W/"<versionId>"` et le champ `meta` (`versionId`, `lastUpdated`).
- **Mention d'avertissement :** les réponses dossier et demande portent le champ `avertissement` : « Informations administratives à titre informatif. Elles ne constituent ni une décision juridique ni une décision foncière. »
- **Documentation :** contrat OpenAPI 3.1 généré et versionné.

### 3.1 Rôles et droits

Le rôle `GESTIONNAIRE_DOSSIERS` s'ajoute aux quatre rôles de `syscad-traitement` (décision DD2). `AGENT_CONTROLE` n'a aucune action ici.

| Action | ADMIN | GESTIONNAIRE\_DOSSIERS | AUTORITE\_VALIDATION | UTILISATEUR\_AUTORISE |
| --- | --- | --- | --- | --- |
| Lire le dossier et son historique | Oui | Oui | Oui, sans `contact` ni `notes` | Non |
| Créer ou modifier le dossier, ajouter un statut | Oui | Oui | Non | Non |
| Déposer une demande d'extrait de plan | Oui | Oui | Non | Oui |
| Déposer une demande de réattribution | Oui | Oui | Non | Non |
| Lister et suivre les demandes | Oui | Oui | Oui | Ses propres demandes seulement |
| Faire avancer une demande | Oui | Oui | Non | Non |
| Déposer et lire une pièce (optionnel) | Oui | Oui | Lecture seule | Non |

« Ses propres demandes » signifie `creePar` égal à `X-User-Id`. Cette matrice est une hypothèse de prototype.

## 4. Ressources

### 4.1 Dossier

Un dossier est rattaché à **une seule parcelle** (`parcelleId`, unique). Il est créé par `PUT`, ou **implicitement** lors du premier dépôt de demande (décision DD9).

| Champ | Description |
| --- | --- |
| `id`, `parcelleId`, `referenceCadastrale` | Identifiants. La référence est copiée depuis la fiche à la création. |
| `etat` | `ouvert` ou `archive` |
| `proprietaires` | Liste de 50 éléments maximum : `id` (attribué par le serveur), `nom` (1 à 200 caractères), `type` (`PERSONNE_PHYSIQUE`, `PERSONNE_MORALE`), `qualite` (`PROPRIETAIRE`, `COPROPRIETAIRE`, `USUFRUITIER`, `AUTRE`), `quotePart` (texte libre, optionnel), `contact` (optionnel, voir DD4) |
| `statuts` | Liste en ajout seul : `id`, `categorie` (`CADASTRAL`, `JURIDIQUE`), `libelle`, `dateEffet`, `source`, `reference` (optionnelle) |
| `notes` | Texte interne, 2 000 caractères maximum |
| `pieces` | Métadonnées des pièces (si activées) |
| `demandes` | Résumés : `id`, `numeroSuivi`, `type`, `etat`, `deposeeLe` |
| `parcelle` | Résumé lu en direct chez `syscad-traitement` : `commune`, `statut`, `referenceCadastrale`. Jamais stocké. |
| `meta` | `versionId`, `lastUpdated` |

Les statuts sont **présentés à titre informatif** : le service ne les interprète pas. Aucun numéro de pièce d'identité n'est collecté.

### 4.2 Demande

| Champ | Description |
| --- | --- |
| `id`, `numeroSuivi` | `numeroSuivi` de la forme `EXT-2026-000001` (extrait) ou `REA-2026-000001` (réattribution), unique, lisible par le demandeur (DD10) |
| `type` | `EXTRAIT_PLAN` ou `REATTRIBUTION` |
| `parcelleId`, `referenceCadastrale` | Rattachement |
| `etat` | `deposee`, `en_cours`, `a_completer`, `cloturee`, `archivee` |
| `demandeur` | `nom` (obligatoire), `qualite` (`PROPRIETAIRE`, `MANDATAIRE`, `AUTRE`), `contact` (optionnel) |
| `objet` | Extrait : objet de la demande, 10 à 500 caractères |
| `motif`, `beneficiaireSouhaite` | Réattribution : `motif` de 20 à 2 000 caractères ; `beneficiaireSouhaite` optionnel (`nom`, `type`). C'est une **information déclarée**, sans effet. |
| `issue` | Renseignée à la clôture : `TRAITEE`, `SANS_SUITE` |
| `creeLe`, `creePar` | Dépôt |
| `historique` | Entrées : `versionId`, `date`, `auteur`, `action`, `de`, `vers`, `motif` |
| `meta` | `versionId`, `lastUpdated` |

`issue = TRAITEE` signifie que le **dossier administratif a été traité** (par exemple, extrait produit ou transmis hors du prototype). Elle ne signifie **jamais** qu'une réattribution est accordée.

## 5. Endpoints

### 5.1 Consulter le dossier — `GET /api/v1/parcelles/{id}/dossier`

| Élément | Spécification |
| --- | --- |
| Rôles | ADMIN, GESTIONNAIRE\_DOSSIERS, AUTORITE\_VALIDATION |
| Réponse 200 | Dossier complet de la section 4.1, filtré par rôle. `ETag` présent. |
| Erreurs | 403, 404 `PARCELLE_INTROUVABLE` (inconnue ou non publiée chez `syscad-traitement`), 404 `DOSSIER_INTROUVABLE` (parcelle connue, aucun dossier) |
| Lecture dégradée | Si `syscad-traitement` est injoignable, le dossier est servi avec `parcelle: null` et `avertissements: ["PARCELLE_NON_VERIFIEE"]`. Si la fiche répond 404 pour un dossier existant, `avertissements: ["PARCELLE_NON_DISPONIBLE"]`. |
| Journal | Chaque consultation est journalisée (auteur, rôle, parcelle). |

```json
{
  "id": "6c1d…", "parcelleId": "3f9a…", "referenceCadastrale": "TEST-A-0001", "etat": "ouvert",
  "parcelle": { "commune": "Commune Test A", "statut": "publie", "referenceCadastrale": "TEST-A-0001" },
  "proprietaires": [ { "id": "a1b2…", "nom": "Propriétaire Test 1", "type": "PERSONNE_PHYSIQUE", "qualite": "PROPRIETAIRE" } ],
  "statuts": [ { "id": "d4e5…", "categorie": "CADASTRAL", "libelle": "Parcelle bâtie", "dateEffet": "2024-01-15", "source": "FACTICE" } ],
  "demandes": [ { "id": "9e8f…", "numeroSuivi": "EXT-2026-000001", "type": "EXTRAIT_PLAN", "etat": "deposee", "deposeeLe": "2026-11-12T09:00:00Z" } ],
  "meta": { "versionId": 3, "lastUpdated": "2026-11-12T09:00:00Z" },
  "avertissement": "Informations administratives à titre informatif…"
}
```

### 5.2 Créer ou modifier le dossier — `PUT /api/v1/parcelles/{id}/dossier`

| Élément | Spécification |
| --- | --- |
| Rôles | ADMIN, GESTIONNAIRE\_DOSSIERS |
| Corps | `etat`, `proprietaires`, `notes`. Les `statuts` et `pieces` ne se modifient pas ici. Le corps remplace les `proprietaires` et les `notes` en entier. |
| Dossier absent | Vérifie la parcelle auprès de `syscad-traitement`, crée le dossier en version 1 : **201 Created**, `Location`, `ETag`. `If-Match` ignoré. |
| Dossier existant | `If-Match` **obligatoire** : 428 `PRECONDITION_REQUISE` s'il manque, 412 `VERSION_OBSOLETE` s'il ne correspond plus. Succès : **200** et nouvelle version. |
| Contenu identique | 200, aucune nouvelle version, `ETag` inchangé. |
| Erreurs | 400 (corps invalide), 403, 404 `PARCELLE_INTROUVABLE`, 412, 428, 503 si la parcelle ne peut pas être vérifiée à la création |

### 5.3 Historique du dossier — `GET /api/v1/parcelles/{id}/dossier/historique`

Mêmes rôles que 5.1, paramètres `page` et `taille`. Versions de la plus récente à la plus ancienne. Chaque entrée : `versionId`, `date`, `auteur`, `action` (`CREATION`, `CREATION_AUTO`, `MISE_A_JOUR`, `AJOUT_STATUT`) et `contenu`, la photographie du dossier à cette version, **filtrée par rôle comme en 5.1**. Erreurs : 403, 404.

### 5.4 Ajouter un statut — `POST /api/v1/parcelles/{id}/dossier/statuts`

Rôles ADMIN et GESTIONNAIRE\_DOSSIERS. Corps : `categorie`, `libelle` (1 à 200), `dateEffet`, `source` (1 à 200), `reference` (optionnelle). **201** avec le statut créé. Le dossier passe à la version suivante ; il n'y a ni modification ni suppression de statut. `If-Match` n'est pas exigé : l'ajout ne remplace rien. Erreurs : 400, 403, 404 `DOSSIER_INTROUVABLE`.

### 5.5 Demande d'extrait de plan — `POST /api/v1/parcelles/{id}/demandes/extrait-plan`

| Élément | Spécification |
| --- | --- |
| Rôles | ADMIN, GESTIONNAIRE\_DOSSIERS, UTILISATEUR\_AUTORISE |
| Corps | `demandeur`, `objet`, `referenceCadastrale` (optionnelle) |
| Contrôles | La parcelle existe et est publiée chez `syscad-traitement`. Si `referenceCadastrale` est fournie, elle doit être égale à celle de la fiche, sinon 422 `REFERENCE_INCOHERENTE`. |
| Effets | Crée la demande à l'état `deposee`, attribue le `numeroSuivi`, crée le dossier s'il n'existe pas (action `CREATION_AUTO`), journalise. |
| Réponse | **201 Created**, `Location: /api/v1/parcelles/{id}/demandes/{demandeId}`, `ETag`, corps de la demande |
| Erreurs | 400, 403, 404 `PARCELLE_INTROUVABLE`, 422, 503 |

```json
{ "demandeur": { "nom": "Demandeur Test", "qualite": "MANDATAIRE" }, "objet": "Extrait du plan pour un dossier de demande de permis" }
```

### 5.6 Demande de réattribution — `POST /api/v1/parcelles/{id}/demandes/reattribution`

Mêmes règles que 5.5, avec les rôles ADMIN et GESTIONNAIRE\_DOSSIERS. Corps : `demandeur`, `motif`, `beneficiaireSouhaite` (optionnel), `referenceCadastrale` (optionnelle). Le service **enregistre et suit** le dossier ; il n'attribue ni ne transfère aucun terrain, et le propriétaire du dossier n'est jamais modifié par une demande.

### 5.7 Lister les demandes — `GET /api/v1/parcelles/{id}/demandes`

Rôles : tous ceux du tableau 3.1 pour « lister et suivre ». Filtres : `type`, `etat`, `depuis` (date de dépôt minimale), `page`, `taille`. Filtres combinés en ET. Résumés : `id`, `numeroSuivi`, `type`, `etat`, `deposeeLe`, `miseAJourLe`. Un UTILISATEUR\_AUTORISE ne reçoit que ses propres demandes. Erreurs : 400 (filtre inconnu), 403, 404 `PARCELLE_INTROUVABLE`.

### 5.8 Suivre une demande — `GET /api/v1/parcelles/{id}/demandes/{demandeId}`

Renvoie la demande complète avec son `historique` (états successifs, tirés des versions de la demande) et l'`ETag`. 404 `DEMANDE_INTROUVABLE` si la demande n'existe pas, n'appartient pas à cette parcelle ou n'est pas visible pour le rôle (un UTILISATEUR\_AUTORISE reçoit 404 pour la demande d'un autre).

### 5.9 Faire avancer une demande — `POST /api/v1/parcelles/{id}/demandes/{demandeId}/transitions`

```json
{ "action": "CLORE", "issue": "TRAITEE", "motif": "Extrait transmis au demandeur" }
```

| Élément | Spécification |
| --- | --- |
| Rôles | ADMIN, GESTIONNAIRE\_DOSSIERS |
| Actions | `PRENDRE_EN_CHARGE`, `DEMANDER_COMPLEMENT`, `REPRENDRE`, `CLORE`, `ARCHIVER` (section 6) |
| Règles | `If-Match` obligatoire (428, 412). `motif` de 10 caractères minimum pour `DEMANDER_COMPLEMENT` et `CLORE`. `issue` obligatoire pour `CLORE`. |
| Réponse 200 | La demande à jour, nouvelle version, `ETag` |
| Erreurs | 403, 404, 409 `TRANSITION_INTERDITE` (action impossible depuis l'état courant), 412, 422 (motif ou issue manquants), 428 |

### 5.10 Pièces (optionnel, décision DD6)

- `POST /api/v1/parcelles/{id}/dossier/pieces`, `multipart/form-data`, rôles ADMIN et GESTIONNAIRE\_DOSSIERS. Champs : `fichier`, `type` (`TITRE`, `PLAN`, `COURRIER`, `EXTRAIT_PLAN`, `AUTRE`), `description` (optionnelle), `demandeId` (optionnel). Formats PDF, PNG et JPEG **détectés par le contenu**, 5 Mo maximum (413, 415). Le nom d'origine n'est jamais utilisé comme chemin : le fichier est stocké sous un UUID. Réponse 201 avec les métadonnées : `id`, `nomOriginal`, `typeMime`, `taille`, `sha256`, `deposeLe`, `deposePar`.
- `GET /api/v1/parcelles/{id}/dossier/pieces/{pieceId}`, rôles ADMIN, GESTIONNAIRE\_DOSSIERS, AUTORITE\_VALIDATION. Téléchargement avec `Content-Disposition: attachment` et `X-Content-Type-Options: nosniff`. Chaque lecture est journalisée.
- Aucune pièce d'identité n'est acceptée en type (minimisation des données).

## 6. Cycle de vie d'une demande

| État | Action | État suivant | Exigences |
| --- | --- | --- | --- |
| `deposee` | `PRENDRE_EN_CHARGE` | `en_cours` |  |
| `en_cours` | `DEMANDER_COMPLEMENT` | `a_completer` | `motif` |
| `a_completer` | `REPRENDRE` | `en_cours` |  |
| `en_cours` | `CLORE` | `cloturee` | `issue`, `motif` |
| `cloturee` | `ARCHIVER` | `archivee` |  |

Toute autre combinaison renvoie 409. `archivee` est un état final. Ces états décrivent le **suivi administratif**, pas une décision juridique ou foncière. Chaque transition crée une version de la demande et une entrée de journal.

## 7. Intégration avec `syscad-traitement`

Cette section résout la décision D11 de la spécification de `syscad-traitement`.

| Besoin | Appel | Utilisation |
| --- | --- | --- |
| Vérifier une parcelle et lire sa référence | `GET /api/v1/parcelles/{id}` (fiche) | Avant création d'un dossier ou d'une demande ; résumé affiché dans le dossier |
| Rechercher des parcelles publiées | `GET /api/v1/parcelles?commune=&reference=&taille=` (recherche) | Jeu de démonstration : choisir de vraies parcelles publiées pour créer des dossiers factices |

- **Un seul sens :** `syscad-dossiers` appelle `syscad-traitement`, jamais l'inverse.
- **Identité de service (DD1) :** les appels portent `X-User-Id: syscad-dossiers` et `X-User-Role: UTILISATEUR_AUTORISE`, valeurs configurables. Ce rôle est le moins privilégié de `syscad-traitement` et suffit pour l'existence, la référence, la commune et le statut. `syscad-traitement` n'a pas besoin de connaître `GESTIONNAIRE_DOSSIERS`. L'identité de l'utilisateur réel reste dans `X-Request-Id` et dans le journal de `syscad-dossiers`. Avec la gateway, ce mécanisme sera remplacé par un jeton de service.
- **Délais et pannes :** délai de connexion 2 s, de lecture 5 s, sans nouvelle tentative. Écriture : 503 `SERVICE_TRAITEMENT_INDISPONIBLE`. Lecture du dossier : mode dégradé (5.1).
- **Aucune copie :** seule la `referenceCadastrale` est conservée, pour la lisibilité des journaux et des demandes. La commune, le statut et la géométrie ne sont jamais stockés ici.
- **Parcelle retirée plus tard :** les dossiers et demandes existants sont conservés ; les nouveaux dépôts sont refusés (404).

## 8. Base de données propre

La base `syscad_dossiers` est **distincte** de celle de `syscad-traitement`, sur son propre conteneur. PostgreSQL suffit : aucune géométrie n'est stockée, donc pas de PostGIS. Aucune clé étrangère ne traverse les deux bases : `parcelle_id` est une référence logique, vérifiée par l'API.

| Table (schéma `dossier`) | Contenu | Écriture |
| --- | --- | --- |
| `dossier` | État courant : `id`, `parcelle_id` unique, `reference_cadastrale`, `etat`, `proprietaires` (JSONB), `notes`, `version_id`, dates et auteurs | Insertion et mise à jour |
| `dossier_version` | Photographie JSONB de chaque version, `action`, auteur, date | Ajout seul |
| `statut_parcelle` | Statuts du dossier | Ajout seul |
| `demande` | État courant : colonnes filtrables (`type`, `etat`, `parcelle_id`, `cree_par`, dates) et champs de la demande | Insertion et mise à jour |
| `demande_version` | Photographie de chaque version, `action`, `motif`, auteur | Ajout seul |
| `piece` | Métadonnées des pièces (si activées) | Insertion |
| Schéma `journal`, table `operation` | Auteur, rôle, date, type, objet, justification, `request_id` | Ajout seul |

Les contraintes sont dans la base : clés étrangères internes, `CHECK` sur les états et les types, unicité de `parcelle_id` dans `dossier`, unicité de `numero_suivi`, index sur `(parcelle_id, etat)`. Les numéros de suivi viennent de deux séquences. Aucune suppression : un dossier se clôt par `etat = archive`.

Le verrouillage optimiste s'appuie sur `version_id` : la mise à jour est de la forme `UPDATE … WHERE id = ? AND version_id = ?`, et zéro ligne modifiée donne 412.

## 9. Données factices et jeu d'essai

Le profil `demo` **n'invente aucune parcelle** : il interroge `syscad-traitement` (recherche) pour obtenir une dizaine de parcelles publiées de « Commune Test A », puis crée environ 5 dossiers (propriétaires fictifs « Propriétaire Test N », statuts avec `source = FACTICE`) et 4 demandes dans des états variés. Si `syscad-traitement` est injoignable, le profil le journalise et ne charge rien.

Les tests d'intégration remplacent `syscad-traitement` par un serveur simulé. Scénarios de bout en bout :

| Cas | Résultat attendu |
| --- | --- |
| `PUT` dossier sans dossier existant | 201, version 1 |
| `PUT` dossier existant sans `If-Match` | 428 |
| `PUT` avec un `If-Match` périmé | 412 |
| `PUT` au contenu identique | 200, version inchangée |
| Ajout d'un statut | 201, dossier en version suivante |
| Dépôt d'extrait sur parcelle sans dossier | 201, dossier créé en `CREATION_AUTO` |
| Dépôt sur parcelle inconnue | 404 `PARCELLE_INTROUVABLE` |
| `syscad-traitement` injoignable, dépôt | 503 |
| `syscad-traitement` injoignable, lecture du dossier | 200 dégradé |
| `referenceCadastrale` différente de la fiche | 422 |
| Cycle complet `deposee` jusqu'à `archivee` | États et historique corrects |
| `ARCHIVER` depuis `deposee` | 409 |
| UTILISATEUR\_AUTORISE lit le dossier | 403 |
| UTILISATEUR\_AUTORISE lit la demande d'un autre | 404 |
| AUTORITE\_VALIDATION lit le dossier | 200 sans `contact` ni `notes` |
| AGENT\_CONTROLE sur tout endpoint | 403 |

## 10. Sécurité et exigences non fonctionnelles

- **Moindre privilège et refus par défaut :** chaque endpoint déclare ses rôles ; champs filtrés **avant** sérialisation, y compris dans l'historique.
- **Données personnelles :** les noms et contacts de propriétaires sont des données personnelles. Collecte minimale, `contact` visible des seuls ADMIN et GESTIONNAIRE\_DOSSIERS, aucun nom ni contact dans les journaux techniques, toute consultation d'un dossier tracée. Les obligations de la réglementation sénégalaise sur la protection des données sont à vérifier avant tout usage réel (DD4).
- **Entrées :** validation côté serveur, tailles maximales, SQL paramétré uniquement, pièces vérifiées par le contenu.
- **Isolation :** base propre, rôles SQL séparés (propriétaire des migrations et rôle applicatif), aucune suppression physique.
- **Journalisation :** auteur, rôle, date, type, objet, justification et `X-Request-Id` pour chaque écriture et chaque consultation de dossier ou de pièce.
- **Performance (indicatif) :** pagination obligatoire, index sur les filtres de demandes.
- **Tests :** contrat OpenAPI vérifié ; tests de bout en bout sur les scénarios de la section 9.

## 11. Intégration à l'API Gateway

La règle de priorité 1 de `syscad-traitement` (section 10) envoie déjà ces chemins vers ce service. Formulation recommandée, qui couvre aussi les chemins sans suffixe :

| Priorité | Motifs | Destination |
| --- | --- | --- |
| 1 | `/api/v1/parcelles/*/dossier`, `/api/v1/parcelles/*/dossier/**`, `/api/v1/parcelles/*/demandes`, `/api/v1/parcelles/*/demandes/**` | `syscad-dossiers` |
| 2 | `/api/v1/parcelles**`, `/api/v1/imports**`, `/api/v1/couches/**`, `/api/v1/exports/**` | `syscad-traitement` |

La gateway valide le jeton puis injecte `X-User-Id`, `X-User-Role` et `X-Request-Id`. Chaque service publie son contrat OpenAPI. Pendant le prototype, `syscad-traitement` écoute sur le port 8080 et `syscad-dossiers` sur le port 8081.

## 12. Décisions ouvertes

| N° | Décision | Hypothèse retenue ici |
| --- | --- | --- |
| DD1 | Identité des appels de service à service | Utilisateur technique `syscad-dossiers`, rôle `UTILISATEUR_AUTORISE` |
| DD2 | Rôle `GESTIONNAIRE_DOSSIERS` et matrice des droits | Section 3.1, à valider avec `syscad-traitement` |
| DD3 | Où vivent les statuts informatifs de la parcelle | Dans ce service (dump, section 6.1), distincts du statut cadastral publié par `syscad-traitement` |
| DD4 | Données personnelles : champs conservés, masquage, base légale, durée de conservation | Champs minimaux, `contact` masqué, vérification juridique à faire |
| DD5 | États, transitions et issues des demandes | Section 6 |
| DD6 | Pièces incluses dans le prototype et stockage | Incluses en dernière phase, fichiers locaux ; peuvent être reportées |
| DD7 | Liste transversale des demandes à traiter | Hors prototype : elle demande une route hors `/parcelles` et donc une règle de gateway |
| DD8 | Production du fichier d'extrait de plan | Hors prototype : le service suit la demande, la pièce résultat est déposée à la main |
| DD9 | Création implicite du dossier au premier dépôt de demande | Oui |
| DD10 | Format du numéro de suivi | `EXT-AAAA-NNNNNN` et `REA-AAAA-NNNNNN`, séquence sans remise à zéro annuelle |
| DD11 | Stack | Identique à `syscad-traitement` : Java 17, Spring Boot, JDBC, Flyway |

## 13. Étapes suivantes

1. Valider DD1 à DD4, prioritaires.
2. Mettre en place la base, le dépôt et le prompt de l'agent (document « Configuration et prompt »).
3. Réaliser le service par phases : socle et client `syscad-traitement`, dossier, demandes, pièces et démonstration.
4. Aligner `syscad-traitement` si besoin (DD2) et compléter la maquette de routage de la gateway.
