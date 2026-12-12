-- 커밋 후 비동기 S3 삭제와 실패 재시도를 위한 삭제 기록
CREATE TABLE portfolio_deletion_outbox
(
    id             BIGINT AUTO_INCREMENT NOT NULL,
    file_url       VARCHAR(2083)         NOT NULL,
    status         VARCHAR(30)           NOT NULL,
    failure_reason TEXT,
    version        BIGINT                NOT NULL DEFAULT 0,
    created_at     datetime(6),
    updated_at     datetime(6),
    CONSTRAINT `PRIMARY` PRIMARY KEY (id)
) ENGINE = InnoDB;

CREATE INDEX idx_portfolio_deletion_outbox_status_id
    ON portfolio_deletion_outbox (status, id);
