ALTER TABLE article
  ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'WAITING',
  ADD COLUMN created_at DATETIME(6) NULL,
  ADD COLUMN completed_at DATETIME(6) NULL;

UPDATE article SET status = 'DONE' WHERE is_read = 1;

-- user_event.created_at도 서울 시각이라 변환 없이 그대로 복사한다
UPDATE article a SET a.created_at = (
  SELECT MIN(e.created_at) FROM user_event e
  WHERE e.article_id = a.id AND e.event_type = 'ARTICLE_SAVED');

UPDATE article a SET a.completed_at = (
  SELECT MAX(e.created_at) FROM user_event e
  WHERE e.article_id = a.id AND e.event_type = 'ARTICLE_MARKED_READ')
WHERE a.status = 'DONE';
