CREATE TABLE dossier.dossier (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    parcelle_id uuid NOT NULL UNIQUE,
    reference_cadastrale varchar(200) NOT NULL,
    etat varchar(20) NOT NULL CHECK (etat IN ('ouvert', 'archive')),
    proprietaires jsonb NOT NULL DEFAULT '[]'::jsonb,
    notes varchar(2000),
    version_id integer NOT NULL CHECK (version_id >= 1),
    cree_le timestamptz NOT NULL,
    cree_par varchar(200) NOT NULL,
    mis_a_jour_le timestamptz NOT NULL,
    mis_a_jour_par varchar(200) NOT NULL
);

CREATE TABLE dossier.dossier_version (
    dossier_id uuid NOT NULL REFERENCES dossier.dossier(id),
    version_id integer NOT NULL CHECK (version_id >= 1),
    date_version timestamptz NOT NULL,
    auteur varchar(200) NOT NULL,
    action varchar(30) NOT NULL CHECK (
        action IN ('CREATION', 'CREATION_AUTO', 'MISE_A_JOUR', 'AJOUT_STATUT')
    ),
    contenu jsonb NOT NULL,
    PRIMARY KEY (dossier_id, version_id)
);

CREATE TABLE dossier.statut_parcelle (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id uuid NOT NULL REFERENCES dossier.dossier(id),
    categorie varchar(20) NOT NULL CHECK (categorie IN ('CADASTRAL', 'JURIDIQUE')),
    libelle varchar(200) NOT NULL,
    date_effet date NOT NULL,
    source varchar(200) NOT NULL,
    reference varchar(200),
    version_id integer NOT NULL,
    cree_le timestamptz NOT NULL,
    cree_par varchar(200) NOT NULL,
    UNIQUE (dossier_id, version_id)
);

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'dossiers_app') THEN
        EXECUTE 'REVOKE UPDATE, DELETE ON dossier.dossier_version, dossier.statut_parcelle FROM dossiers_app';
    END IF;
END
$$;

CREATE TABLE journal.operation (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    date_operation timestamptz NOT NULL,
    auteur varchar(200) NOT NULL,
    role varchar(40) NOT NULL,
    type_operation varchar(60) NOT NULL,
    objet_type varchar(40) NOT NULL,
    objet_id varchar(200) NOT NULL,
    justification varchar(2000),
    request_id varchar(200) NOT NULL
);

CREATE INDEX dossier_version_date_idx ON dossier.dossier_version (dossier_id, version_id DESC);
CREATE INDEX statut_parcelle_dossier_idx ON dossier.statut_parcelle (dossier_id, id);
