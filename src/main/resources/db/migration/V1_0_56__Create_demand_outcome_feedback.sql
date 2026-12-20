CREATE TABLE demand_outcome_feedback
(
    id                       VARCHAR(255) PRIMARY KEY,
    demand_id                VARCHAR(255) NOT NULL UNIQUE,
    researcher_id            VARCHAR(255) NOT NULL,
    found                    BOOLEAN,
    helped_by_vaikaparts     BOOLEAN,
    reminder_scheduled_at    TIMESTAMP,
    reminder_delivered_at    TIMESTAMP,
    CONSTRAINT fk_demand_outcome_feedback_demand
        FOREIGN KEY (demand_id) REFERENCES demands (id),
    CONSTRAINT fk_demand_outcome_feedback_researcher
        FOREIGN KEY (researcher_id) REFERENCES researchers (id)
);
