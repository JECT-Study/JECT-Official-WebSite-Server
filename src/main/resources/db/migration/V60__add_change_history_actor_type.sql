ALTER TABLE change_history
    ADD COLUMN actor_type VARCHAR(20) NULL,
    ADD COLUMN actor_key VARCHAR(100) NULL;

UPDATE change_history
SET actor_type = 'USER'
WHERE actor_type IS NULL;

ALTER TABLE change_history
    MODIFY COLUMN actor_type VARCHAR(20) NOT NULL,
    ADD CONSTRAINT chk_change_history_actor_identity CHECK (
        (actor_type = 'USER' AND actor_id IS NOT NULL AND actor_key IS NULL)
        OR (actor_type = 'SYSTEM' AND actor_id IS NULL AND actor_key IS NOT NULL AND actor_key <> '')
    );
