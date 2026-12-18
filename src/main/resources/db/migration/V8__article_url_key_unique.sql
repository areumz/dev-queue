ALTER TABLE article MODIFY url_key VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, ADD CONSTRAINT uk_article_user_url_key UNIQUE (user_id, url_key);
