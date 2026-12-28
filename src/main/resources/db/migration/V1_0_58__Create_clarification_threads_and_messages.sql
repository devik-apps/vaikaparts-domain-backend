CREATE UNIQUE INDEX uq_offers_id_demand_seller ON offers (id, demand_id, seller_id);

CREATE TABLE clarification_threads
(
    id            VARCHAR(36)  PRIMARY KEY,
    demand_id     VARCHAR(255) NOT NULL,
    seller_id     VARCHAR(255) NOT NULL,
    researcher_id VARCHAR(255) NOT NULL,
    offer_id      VARCHAR(255),
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL,
    CONSTRAINT uq_clarification_thread_demand_seller UNIQUE (demand_id, seller_id),
    CONSTRAINT fk_clarification_thread_demand FOREIGN KEY (demand_id) REFERENCES demands (id),
    CONSTRAINT fk_clarification_thread_seller FOREIGN KEY (seller_id) REFERENCES sellers (id),
    CONSTRAINT fk_clarification_thread_researcher FOREIGN KEY (researcher_id) REFERENCES researchers (id),
    CONSTRAINT fk_clarification_thread_offer FOREIGN KEY (offer_id, demand_id, seller_id)
        REFERENCES offers (id, demand_id, seller_id)
);

CREATE TABLE clarification_messages
(
    id         VARCHAR(36)  PRIMARY KEY,
    thread_id  VARCHAR(36)  NOT NULL,
    sender_id  VARCHAR(255) NOT NULL,
    topic      VARCHAR(32)  NOT NULL,
    body       VARCHAR(500) NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    CONSTRAINT fk_clarification_message_thread FOREIGN KEY (thread_id) REFERENCES clarification_threads (id),
    CONSTRAINT fk_clarification_message_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT ck_clarification_message_topic CHECK (topic IN ('PART_REFERENCE', 'VEHICLE_COMPATIBILITY', 'PART_CONDITION', 'AVAILABILITY', 'PRICE_DELIVERY', 'OTHER')),
    CONSTRAINT ck_clarification_message_body_length CHECK (char_length(body) BETWEEN 1 AND 500)
);

CREATE INDEX idx_clarification_messages_thread_created_at
    ON clarification_messages (thread_id, created_at);
