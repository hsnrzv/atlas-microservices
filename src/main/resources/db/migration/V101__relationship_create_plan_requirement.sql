-- V101 relationship: the requirements of a living plan (BE-8.51): what must be true before the move ("flat with two
-- rooms", "notice period agreed", "budget for deposit"), each ticked off by the owner. Embedded in the plan's PUT
-- (full replacement) and ordered by position; at most 50 per plan. The composite FK carries the owner, so a
-- requirement always belongs to a plan of the same owner.

CREATE TABLE relationship_plan_requirement (
    plan_id  UUID         NOT NULL,
    position SMALLINT     NOT NULL,
    owner_id UUID         NOT NULL,
    text     VARCHAR(300) NOT NULL,
    category VARCHAR(16)  NOT NULL,
    met      BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_relationship_plan_requirement PRIMARY KEY (plan_id, position),
    CONSTRAINT fk_relationship_plan_requirement_plan FOREIGN KEY (owner_id, plan_id)
        REFERENCES relationship_living_plan (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_relationship_plan_requirement_text_not_blank CHECK (length(btrim(text)) > 0),
    CONSTRAINT ck_relationship_plan_requirement_category CHECK (category IN
        ('HOUSING', 'FINANCIAL', 'PRACTICAL', 'AGREEMENT', 'OTHER')),
    CONSTRAINT ck_relationship_plan_requirement_position CHECK (position BETWEEN 0 AND 49)
);
COMMENT ON TABLE relationship_plan_requirement IS 'Module relationship. A requirement of a living plan, ticked off by the owner; removed with the plan.';
