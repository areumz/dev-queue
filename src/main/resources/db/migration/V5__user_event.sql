CREATE TABLE user_event (
  id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT      NOT NULL,
  article_id BIGINT      NOT NULL,
  event_type VARCHAR(30) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_user_event_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE,
  KEY idx_user_event_user_created (user_id, created_at),
  KEY idx_user_event_article (article_id, event_type)
);
