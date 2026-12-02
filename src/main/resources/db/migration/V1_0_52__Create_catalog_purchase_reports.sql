CREATE TABLE catalog_purchase_reports (
    id VARCHAR(255) PRIMARY KEY,
    item_id VARCHAR(255) NOT NULL REFERENCES catalog_items(id),
    buyer_id VARCHAR(255) NOT NULL REFERENCES researchers(id),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'DISMISSED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_catalog_purchase_report UNIQUE (item_id, buyer_id)
);

CREATE INDEX idx_catalog_purchase_reports_item ON catalog_purchase_reports(item_id);
