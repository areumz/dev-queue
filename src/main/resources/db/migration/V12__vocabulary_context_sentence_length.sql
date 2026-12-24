-- V10이 만든 500자 칸을 Hibernate(ddl-auto=update)가 255자로 줄여 놓은 서버를 되돌린다.
-- 이미 500자인 DB에서는 아무 일도 하지 않는다.
ALTER TABLE vocabulary MODIFY COLUMN context_sentence VARCHAR(500) NULL;
