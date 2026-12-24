-- 옛 앱으로 되돌려도 글을 읽을 수 있게 한다(옛 앱은 is_read를 primitive boolean으로 읽어 NULL이면 예외)
UPDATE article SET is_read = 0 WHERE is_read IS NULL;
ALTER TABLE article ALTER COLUMN is_read SET DEFAULT b'0';
