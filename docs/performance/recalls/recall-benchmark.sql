SELECT 'Q1 - Annual date range' AS benchmark;

EXPLAIN ANALYZE
SELECT r.recall_id, r.recall_number, r.recall_date, r.title
FROM Recalls r
WHERE r.recall_date >= '2024-01-01'
  AND r.recall_date <= '2024-12-31'
ORDER BY r.recall_date DESC, r.recall_id DESC;

SELECT 'Q2 - Single-day date range' AS benchmark;

EXPLAIN ANALYZE
SELECT r.recall_id, r.recall_number, r.recall_date, r.title
FROM Recalls r
WHERE r.recall_date >= '2026-11-19'
  AND r.recall_date <= '2026-11-19'
ORDER BY r.recall_date DESC, r.recall_id DESC;

SELECT 'Q3 - Product type' AS benchmark;

EXPLAIN ANALYZE
SELECT r.recall_id, r.recall_number, r.recall_date, r.title
FROM Recalls r
WHERE EXISTS (
    SELECT 1
    FROM Recall_Products p
    WHERE p.recall_id = r.recall_id
      AND p.product_type = 'Refrigerators'
)
ORDER BY r.recall_date DESC, r.recall_id DESC;

SELECT 'Q4 - Keyword search' AS benchmark;

EXPLAIN ANALYZE
SELECT r.recall_id, r.recall_number, r.recall_date, r.title
FROM Recalls r
WHERE (
    r.title LIKE '%Samsung%' ESCAPE '!'
    OR r.description LIKE '%Samsung%' ESCAPE '!'
    OR EXISTS (
        SELECT 1
        FROM Recall_Products p
        WHERE p.recall_id = r.recall_id
          AND p.product_name LIKE '%Samsung%' ESCAPE '!'
    )
    OR EXISTS (
        SELECT 1
        FROM Recall_Manufacturers rm
        JOIN Manufacturers m
          ON m.manufacturer_id = rm.manufacturer_id
        WHERE rm.recall_id = r.recall_id
          AND m.manufacturer_name LIKE '%Samsung%' ESCAPE '!'
    )
)
ORDER BY r.recall_date DESC, r.recall_id DESC;
