ALTER TABLE tasks ADD COLUMN sync_version bigint NOT NULL DEFAULT 0;
CREATE TABLE task_mutations (
    owner_id varchar(36) NOT NULL,
    mutation_key varchar(96) NOT NULL,
    task_id varchar(36) NOT NULL,
    payload_hash varchar(64) NOT NULL,
    result_json text,
    PRIMARY KEY (owner_id, mutation_key)
);
