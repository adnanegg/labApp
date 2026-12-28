-- Démonstration n° 2 : aucune trace de la clôture ratée. Remplacer 40 par le numéro du dossier.
USE autovisa;
SET @n = 40;
SELECT d.numero, d.etat, pv.verdict, pv.date_cloture, v.date_validite, u.compteur_visites,
       (SELECT COUNT(*) FROM facture f WHERE f.numero_dossier = d.numero) AS factures,
       (SELECT valeur FROM compteur WHERE nom = 'FACTURE') AS dernier_numero_facture
FROM dossier d JOIN proces_verbal pv ON pv.numero_dossier = d.numero
JOIN vehicule v ON v.immatriculation = d.immatriculation JOIN utilisateur u ON u.id = d.inspecteur_id
WHERE d.numero = @n;
