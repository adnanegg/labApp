-- AUTO-VISA : schéma pour MySQL 8 / MariaDB 10.4 et plus.
-- Attention : ce script repart d'une base vide.
DROP DATABASE IF EXISTS autovisa;
CREATE DATABASE autovisa CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE autovisa;

CREATE TABLE vehicule (
  immatriculation VARCHAR(20)  NOT NULL PRIMARY KEY,
  categorie       VARCHAR(10)  NOT NULL,
  marque          VARCHAR(50)  NOT NULL,
  modele          VARCHAR(50)  NOT NULL,
  couleur         VARCHAR(30)  NOT NULL,
  proprietaire    VARCHAR(100) NOT NULL,
  date_validite   DATE
) ENGINE=InnoDB;

CREATE TABLE utilisateur (
  id               INT AUTO_INCREMENT PRIMARY KEY,
  identifiant      VARCHAR(40)  NOT NULL UNIQUE,
  empreinte        VARCHAR(200) NOT NULL,
  nom              VARCHAR(50)  NOT NULL,
  prenom           VARCHAR(50)  NOT NULL,
  role             VARCHAR(12)  NOT NULL,
  compteur_visites INT          NOT NULL DEFAULT 0,
  actif            BOOLEAN      NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE appareil (
  id             INT AUTO_INCREMENT PRIMARY KEY,
  numero_serie   VARCHAR(40) NOT NULL UNIQUE,
  designation    VARCHAR(80) NOT NULL,
  code_pilote    VARCHAR(20) NOT NULL,
  fin_etalonnage DATE        NOT NULL,
  actif          BOOLEAN     NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE habilitation (
  inspecteur_id   INT  NOT NULL,
  appareil_id     INT  NOT NULL,
  date_obtention  DATE NOT NULL,
  date_expiration DATE NOT NULL,
  PRIMARY KEY (inspecteur_id, appareil_id),
  FOREIGN KEY (inspecteur_id) REFERENCES utilisateur (id),
  FOREIGN KEY (appareil_id)   REFERENCES appareil (id)
) ENGINE=InnoDB;

CREATE TABLE piste (
  numero  INT         NOT NULL PRIMARY KEY,
  libelle VARCHAR(30) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE dossier (
  numero          BIGINT      NOT NULL PRIMARY KEY,
  immatriculation VARCHAR(20) NOT NULL,
  inspecteur_id   INT         NOT NULL,
  piste_numero    INT         NOT NULL,
  date_ouverture  DATETIME    NOT NULL,
  etat            VARCHAR(25) NOT NULL,
  motif_fin       VARCHAR(255),
  FOREIGN KEY (immatriculation) REFERENCES vehicule (immatriculation),
  FOREIGN KEY (inspecteur_id)   REFERENCES utilisateur (id),
  FOREIGN KEY (piste_numero)    REFERENCES piste (numero)
) ENGINE=InnoDB;
CREATE INDEX idx_dossier_ouverture ON dossier (date_ouverture);
CREATE INDEX idx_dossier_etat      ON dossier (etat);

-- Composition : le procès-verbal et ses lignes disparaissent avec le dossier (CASCADE).
CREATE TABLE proces_verbal (
  numero_dossier BIGINT   NOT NULL,
  rang           INT      NOT NULL,
  date_cloture   DATETIME,
  verdict        VARCHAR(15),
  immobilisation BOOLEAN  NOT NULL DEFAULT FALSE,
  motif          VARCHAR(255),
  PRIMARY KEY (numero_dossier, rang),
  FOREIGN KEY (numero_dossier) REFERENCES dossier (numero) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE INDEX idx_pv_cloture ON proces_verbal (date_cloture);

-- Association : l'appareil et l'inspecteur survivent aux lignes qui les citent.
CREATE TABLE ligne_controle (
  numero_dossier BIGINT      NOT NULL,
  rang           INT         NOT NULL,
  code_point     VARCHAR(20) NOT NULL,
  ordre          INT         NOT NULL,
  gravite        VARCHAR(10) NOT NULL,
  valeur         DOUBLE,
  observation    VARCHAR(255),
  inspecteur_id  INT         NOT NULL,
  appareil_id    INT,
  horodatage     DATETIME    NOT NULL,
  PRIMARY KEY (numero_dossier, rang, code_point),
  FOREIGN KEY (numero_dossier, rang) REFERENCES proces_verbal (numero_dossier, rang) ON DELETE CASCADE,
  FOREIGN KEY (inspecteur_id) REFERENCES utilisateur (id),
  FOREIGN KEY (appareil_id)   REFERENCES appareil (id)
) ENGINE=InnoDB;

CREATE TABLE facture (
  numero          BIGINT        NOT NULL PRIMARY KEY,
  numero_dossier  BIGINT        NOT NULL,
  rang            INT           NOT NULL,
  date_emission   DATETIME      NOT NULL,
  client          VARCHAR(100)  NOT NULL,
  immatriculation VARCHAR(20)   NOT NULL,
  designation     VARCHAR(100)  NOT NULL,
  montant_ht      DECIMAL(10,2) NOT NULL,
  UNIQUE (numero_dossier, rang),
  FOREIGN KEY (numero_dossier, rang) REFERENCES proces_verbal (numero_dossier, rang)
) ENGINE=InnoDB;

CREATE TABLE compteur (
  nom    VARCHAR(20) NOT NULL PRIMARY KEY,
  valeur BIGINT      NOT NULL
) ENGINE=InnoDB;

CREATE TABLE journal (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  horodatage  DATETIME     NOT NULL,
  nature      VARCHAR(10)  NOT NULL,
  utilisateur VARCHAR(100) NOT NULL,
  operation   VARCHAR(150) NOT NULL,
  detail      VARCHAR(500) NOT NULL
) ENGINE=InnoDB;
CREATE INDEX idx_journal_date ON journal (horodatage);

-- Dernier rempart : même hors de l'application, une valeur relevée ne se modifie pas.
CREATE TRIGGER ligne_controle_figee BEFORE UPDATE ON ligne_controle
  FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Une ligne de controle enregistree ne se modifie plus';
