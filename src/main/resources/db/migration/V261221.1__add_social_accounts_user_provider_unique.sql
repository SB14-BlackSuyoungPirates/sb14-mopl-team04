-- 한 사용자가 같은 제공자(예: 구글)의 계정을 여러 개 연결하지 못하게 함
ALTER TABLE social_accounts
    ADD CONSTRAINT uq_social_accounts_user_provider UNIQUE (user_id, provider);
