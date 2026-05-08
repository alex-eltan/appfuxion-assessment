CREATE TABLE tenants (
    id          VARCHAR(36)     NOT NULL PRIMARY KEY,
    name        VARCHAR(255)    NOT NULL,
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE campaigns (
    id                  VARCHAR(36)     NOT NULL PRIMARY KEY,
    tenant_id           VARCHAR(36)     NOT NULL,
    name                VARCHAR(255)    NOT NULL,
    channel             VARCHAR(10)     NOT NULL COMMENT 'EMAIL, SMS, PUSH',
    message_template    TEXT            NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    total_recipients    INT             NOT NULL DEFAULT 0,
    sent_count          INT             NOT NULL DEFAULT 0,
    failed_count        INT             NOT NULL DEFAULT 0,
    scheduled_at        DATETIME        NULL,
    started_at          DATETIME        NULL,
    completed_at        DATETIME        NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_campaigns_tenant_id     ON campaigns(tenant_id);
CREATE INDEX idx_campaigns_status        ON campaigns(status);
CREATE INDEX idx_campaigns_tenant_status ON campaigns(tenant_id, status);

CREATE TABLE recipients (
    id              CHAR(36)        NOT NULL PRIMARY KEY,
    campaign_id     CHAR(36)        NOT NULL,
    tenant_id       CHAR(36)        NOT NULL,
    recipient_id    VARCHAR(255)    NOT NULL  COMMENT 'External business ID from CSV',
    email           VARCHAR(320)    NULL,
    phone           VARCHAR(30)     NULL,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_recipients_campaign_recipient UNIQUE (campaign_id, recipient_id)
);
CREATE INDEX idx_recipients_campaign_id ON recipients(campaign_id);
CREATE INDEX idx_recipients_tenant_id   ON recipients(tenant_id);

CREATE TABLE notification_jobs (
    id                  VARCHAR(36)        NOT NULL PRIMARY KEY,
    campaign_id         VARCHAR(36)        NOT NULL,
    tenant_id           VARCHAR(36)        NOT NULL,
    recipient_id        VARCHAR(36)        NOT NULL,
    channel             VARCHAR(10)     NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    idempotency_key     VARCHAR(512)    NOT NULL,
    error_message       TEXT            NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_jobs_campaign_id     ON notification_jobs(campaign_id);
CREATE INDEX idx_jobs_tenant_id       ON notification_jobs(tenant_id);
CREATE INDEX idx_jobs_status          ON notification_jobs(status);
CREATE INDEX idx_jobs_campaign_status ON notification_jobs(campaign_id, status);

CREATE TABLE delivery_log (
    id                  CHAR(36)        NOT NULL PRIMARY KEY,
    notification_job_id CHAR(36)        NOT NULL,
    tenant_id           CHAR(36)        NOT NULL,
    status              VARCHAR(10)     NOT NULL COMMENT 'SENT or FAILED',
    provider_message_id VARCHAR(255)    NULL,
    error_code          VARCHAR(100)    NULL,
    error_message       TEXT            NULL,
    latency_ms          BIGINT          NULL,
    attempted_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_log_job_id     ON delivery_log(notification_job_id);
CREATE INDEX idx_log_tenant_id  ON delivery_log(tenant_id);

INSERT INTO tenants (id, name) VALUES
    ('11111111-1111-1111-1111-111111111111', 'Acme Bank'),
    ('22222222-2222-2222-2222-222222222222', 'SkyAir Airlines'),
    ('33333333-3333-3333-3333-333333333333', 'ShopNow Ecom');