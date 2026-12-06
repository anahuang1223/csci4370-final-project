SELECT 'Q1 - Exact UPC lookup, listed UPC with leading zero' AS benchmark;

EXPLAIN ANALYZE
SELECT DISTINCT recall_id
FROM Recall_UPCs
WHERE upc = '082392519186'
ORDER BY recall_id;

SELECT 'Q2 - Exact UPC lookup, UPC not in the catalog' AS benchmark;

EXPLAIN ANALYZE
SELECT DISTINCT recall_id
FROM Recall_UPCs
WHERE upc = '012345678905'
ORDER BY recall_id;
