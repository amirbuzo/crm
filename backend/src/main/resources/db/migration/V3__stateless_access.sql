ALTER TABLE users ADD COLUMN tokenversion INTEGER NOT NULL DEFAULT 0;
ALTER TABLE userentitypermission ADD COLUMN resource VARCHAR(50);
ALTER TABLE userentitypermission ADD COLUMN readright BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE userentitypermission ADD COLUMN writeright BOOLEAN NOT NULL DEFAULT true;
CREATE INDEX ix_record_permissions ON userentitypermission(userrefid,resource,entityid) WHERE isactive=true;
