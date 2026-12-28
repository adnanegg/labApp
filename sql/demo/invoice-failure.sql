-- Demo no. 2 (MySQL / MariaDB): from now on, the last write of the closing fails.
USE autovisa;
CREATE TRIGGER demo_invoice_failure BEFORE INSERT ON invoice
  FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Deliberate failure: invoice refused';
