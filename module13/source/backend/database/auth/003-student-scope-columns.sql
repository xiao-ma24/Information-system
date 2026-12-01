-- 仅升级旧的本地账号库：已有001但缺少这两列时，执行一次，再执行002。
-- 新库的001已含这两列，不运行本文件。不得在云业务库执行。
ALTER TABLE scaffold_auth_account ADD COLUMN unit_id VARCHAR(80);
ALTER TABLE scaffold_auth_account ADD COLUMN batch_id VARCHAR(80);
