CREATE TABLE IF NOT EXISTS digital_assets (
    id INT AUTO_INCREMENT PRIMARY KEY,
    source VARCHAR(32) NOT NULL,
    external_id VARCHAR(64) NOT NULL,
    title VARCHAR(512) NOT NULL,
    author VARCHAR(512) NOT NULL,
    text_url VARCHAR(2048) NOT NULL,
    UNIQUE KEY digital_source_id (source, external_id)
);
CREATE TABLE IF NOT EXISTS digital_reading_progress (
    user_id INT NOT NULL,
    asset_id INT NOT NULL,
    character_offset INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, asset_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (asset_id) REFERENCES digital_assets(id)
);
CREATE TABLE IF NOT EXISTS digital_bookmarks (
    user_id INT NOT NULL,
    asset_id INT NOT NULL,
    character_offset INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, asset_id, character_offset),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (asset_id) REFERENCES digital_assets(id)
);
