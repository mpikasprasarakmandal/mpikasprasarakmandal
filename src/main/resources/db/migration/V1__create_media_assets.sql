CREATE TABLE media_assets (
                              id BIGSERIAL PRIMARY KEY,
                              cause_slug VARCHAR(50) NOT NULL,
                              title VARCHAR(200) NOT NULL,
                              description VARCHAR(2000),
                              media_type VARCHAR(20) NOT NULL,
                              source_type VARCHAR(20) NOT NULL,
                              media_url VARCHAR(2048) NOT NULL,
                              cloudinary_public_id VARCHAR(255),
                              published BOOLEAN NOT NULL DEFAULT FALSE,
                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                              CONSTRAINT chk_media_type
                                  CHECK (media_type IN ('IMAGE', 'VIDEO')),

                              CONSTRAINT chk_source_type
                                  CHECK (source_type IN ('CLOUDINARY', 'YOUTUBE'))
);

CREATE INDEX idx_media_assets_cause_published_created
    ON media_assets (cause_slug, published, created_at DESC);

CREATE INDEX idx_media_assets_published_created
    ON media_assets (published, created_at DESC);