CREATE TABLE catalog_fraud_reports (
    id VARCHAR(255) PRIMARY KEY,
    item_id VARCHAR(255) NOT NULL REFERENCES catalog_items(id),
    reporter_id VARCHAR(255) NOT NULL REFERENCES researchers(id),
    reason VARCHAR(1000) NOT NULL CHECK (length(trim(reason)) > 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_catalog_fraud_report UNIQUE (item_id, reporter_id)
);
