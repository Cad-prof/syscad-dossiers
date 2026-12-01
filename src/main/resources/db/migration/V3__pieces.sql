CREATE TABLE dossier.piece (
    id uuid PRIMARY KEY,
    dossier_id uuid NOT NULL REFERENCES dossier.dossier(id),
    demande_id uuid REFERENCES dossier.demande(id),
    nom_original varchar(255) NOT NULL,
    type_mime varchar(100) NOT NULL CHECK (type_mime IN ('application/pdf', 'image/png', 'image/jpeg')),
    taille bigint NOT NULL CHECK (taille BETWEEN 1 AND 5242880),
    sha256 char(64) NOT NULL,
    type varchar(30) NOT NULL CHECK (type IN ('TITRE', 'PLAN', 'COURRIER', 'EXTRAIT_PLAN', 'AUTRE')),
    description varchar(500),
    depose_le timestamptz NOT NULL,
    depose_par varchar(200) NOT NULL
);

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'dossiers_app') THEN
        EXECUTE 'REVOKE UPDATE, DELETE ON dossier.piece FROM dossiers_app';
    END IF;
END
$$;
CREATE INDEX piece_dossier_idx ON dossier.piece (dossier_id, depose_le, id);
