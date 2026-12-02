CREATE TABLE catalog_contact_unlocks (
    id VARCHAR(255) PRIMARY KEY,
    item_id VARCHAR(255) NOT NULL REFERENCES catalog_items(id),
    buyer_id VARCHAR(255) NOT NULL REFERENCES researchers(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_catalog_contact_unlock UNIQUE (item_id, buyer_id)
);
