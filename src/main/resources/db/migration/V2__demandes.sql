CREATE SEQUENCE dossier.seq_extrait_plan START WITH 1;
CREATE SEQUENCE dossier.seq_reattribution START WITH 1;

CREATE TABLE dossier.demande (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    dossier_id uuid NOT NULL REFERENCES dossier.dossier(id),
    parcelle_id uuid NOT NULL,
    reference_cadastrale varchar(200) NOT NULL,
    numero_suivi varchar(32) NOT NULL UNIQUE,
    type varchar(30) NOT NULL CHECK (type IN ('EXTRAIT_PLAN', 'REATTRIBUTION')),
    etat varchar(30) NOT NULL CHECK (etat IN ('deposee', 'en_cours', 'a_completer', 'cloturee', 'archivee')),
    cree_par varchar(200) NOT NULL,
    cree_le timestamptz NOT NULL,
    mis_a_jour_le timestamptz NOT NULL,
    version_id integer NOT NULL CHECK (version_id >= 1),
    demandeur jsonb NOT NULL,
    objet varchar(500),
    motif varchar(2000),
    beneficiaire_souhaite jsonb,
    issue varchar(20) CHECK (issue IN ('TRAITEE', 'SANS_SUITE'))
);

CREATE TABLE dossier.demande_version (
    demande_id uuid NOT NULL REFERENCES dossier.demande(id),
    version_id integer NOT NULL CHECK (version_id >= 1),
    date_version timestamptz NOT NULL,
    auteur varchar(200) NOT NULL,
    action varchar(40) NOT NULL,
    motif varchar(2000),
    contenu jsonb NOT NULL,
    PRIMARY KEY (demande_id, version_id)
);

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'dossiers_app') THEN
        EXECUTE 'REVOKE UPDATE, DELETE ON dossier.demande_version FROM dossiers_app';
    END IF;
END
$$;

CREATE INDEX demande_parcelle_etat_idx ON dossier.demande (parcelle_id, etat, cree_le DESC, id);
CREATE INDEX demande_cree_par_idx ON dossier.demande (cree_par, parcelle_id);
CREATE INDEX demande_type_etat_idx ON dossier.demande (type, etat);
