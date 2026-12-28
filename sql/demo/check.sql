-- Demo no. 2: no trace of the failed closing. Replace 40 with the inspection number.
USE autovisa;
SET @n = 40;
SELECT i.number, i.state, r.verdict, r.closed_at, v.valid_until, u.inspection_count,
       (SELECT COUNT(*) FROM invoice f WHERE f.inspection_number = i.number) AS invoices,
       (SELECT value FROM counter WHERE name = 'INVOICE') AS last_invoice_number
FROM inspection i JOIN report r ON r.inspection_number = i.number
JOIN vehicle v ON v.plate_number = i.plate_number JOIN app_user u ON u.id = i.inspector_id
WHERE i.number = @n;
