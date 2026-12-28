-- Démonstration n° 2 (MySQL / MariaDB) : à partir de maintenant, la dernière écriture de la clôture échoue.
USE autovisa;
CREATE TRIGGER demo_panne_facture BEFORE INSERT ON facture
  FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Panne provoquee : facture refusee';
