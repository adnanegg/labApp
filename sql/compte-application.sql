-- Compte de l'application (MySQL / MariaDB) : lecture et écriture des données, rien d'autre.
-- Changez le mot de passe ici et dans autovisa.properties.
CREATE USER IF NOT EXISTS 'autovisa'@'%' IDENTIFIED BY 'a_remplacer';
CREATE USER IF NOT EXISTS 'autovisa'@'localhost' IDENTIFIED BY 'a_remplacer';
GRANT SELECT, INSERT, UPDATE, DELETE ON autovisa.* TO 'autovisa'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON autovisa.* TO 'autovisa'@'localhost';
