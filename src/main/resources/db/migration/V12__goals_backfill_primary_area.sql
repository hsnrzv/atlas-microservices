-- Every goal has a primary Life Dimension (POST /goals requires primaryAreaKey, PATCH cannot clear it).
-- Backfill goals created without one with CAREER, the dimension the frontend displayed for them:
-- promote an existing CAREER secondary assignment, otherwise insert a CAREER primary.

UPDATE goal_ikigai_area a
SET role = 'PRIMARY', weight = NULL
WHERE a.area_key = 'CAREER'
  AND a.role = 'SECONDARY'
  AND NOT EXISTS (SELECT 1 FROM goal_ikigai_area p WHERE p.goal_id = a.goal_id AND p.role = 'PRIMARY');

INSERT INTO goal_ikigai_area (goal_id, area_key, role)
SELECT g.id, 'CAREER', 'PRIMARY'
FROM goal g
WHERE NOT EXISTS (SELECT 1 FROM goal_ikigai_area p WHERE p.goal_id = g.id AND p.role = 'PRIMARY');
