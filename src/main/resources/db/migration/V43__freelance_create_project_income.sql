-- V43 freelance: a project's income (project-instruction §6.6, BE-8.34). Payments are recorded once, in finance, as
-- INCOME goal impacts; this table only says which project an impact belongs to. impact_id is a logical reference to
-- finance_goal_impact.id (no FK across modules); finance publishes no deletion event, so a link whose impact is gone
-- is ignored on read and dropped on the project's next write. One impact belongs to at most one project.

CREATE TABLE freelance_project_income (
    project_id UUID NOT NULL,
    impact_id  UUID NOT NULL,
    owner_id   UUID NOT NULL,
    CONSTRAINT pk_freelance_project_income PRIMARY KEY (project_id, impact_id),
    CONSTRAINT fk_freelance_project_income_project FOREIGN KEY (owner_id, project_id)
        REFERENCES freelance_project (owner_id, id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX ux_freelance_project_income_impact ON freelance_project_income (owner_id, impact_id);
COMMENT ON TABLE freelance_project_income IS 'Module freelance. Links a project to the finance INCOME goal impacts it earns.';
COMMENT ON COLUMN freelance_project_income.impact_id IS 'Logical reference to finance_goal_impact.id (finance module).';
