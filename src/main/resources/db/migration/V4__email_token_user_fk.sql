ALTER TABLE email_token ADD CONSTRAINT fk_email_token_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE;
