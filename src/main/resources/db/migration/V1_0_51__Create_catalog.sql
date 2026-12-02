CREATE TABLE catalog_items (
    id VARCHAR(255) PRIMARY KEY,
    seller_id VARCHAR(255) NOT NULL REFERENCES sellers(id),
    name VARCHAR(255) NOT NULL,
    car_brand VARCHAR(255) NOT NULL,
    car_model VARCHAR(255) NOT NULL,
    car_year INTEGER NOT NULL,
    part_category VARCHAR(100) NOT NULL,
    condition VARCHAR(100) NOT NULL,
    price NUMERIC(19, 2) NOT NULL CHECK (price > 0),
    description TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE catalog_item_photos (
    item_id VARCHAR(255) NOT NULL REFERENCES catalog_items(id) ON DELETE CASCADE,
    image_key TEXT NOT NULL
);
CREATE INDEX idx_catalog_status_created ON catalog_items(status, created_at DESC);
CREATE INDEX idx_catalog_seller ON catalog_items(seller_id);
