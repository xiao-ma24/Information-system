-- 荐购补充责任者、出版信息
ALTER TABLE lib_recommend
  ADD COLUMN author VARCHAR(100) NOT NULL DEFAULT '' AFTER reader_title,
  ADD COLUMN publisher VARCHAR(100) NOT NULL DEFAULT '' AFTER author,
  ADD COLUMN publish_info VARCHAR(200) NULL AFTER publisher;
