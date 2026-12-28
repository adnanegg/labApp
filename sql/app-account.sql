-- Application account (MySQL / MariaDB): reads and writes data, nothing else.
-- Change the password here and in autovisa.properties.
CREATE USER IF NOT EXISTS 'autovisa'@'%' IDENTIFIED BY 'change_me';
CREATE USER IF NOT EXISTS 'autovisa'@'localhost' IDENTIFIED BY 'change_me';
GRANT SELECT, INSERT, UPDATE, DELETE ON autovisa.* TO 'autovisa'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON autovisa.* TO 'autovisa'@'localhost';
