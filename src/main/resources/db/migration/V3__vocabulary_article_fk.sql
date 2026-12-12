ALTER TABLE vocabulary ADD CONSTRAINT fk_vocabulary_article FOREIGN KEY (article_id) REFERENCES article (id) ON DELETE CASCADE;
