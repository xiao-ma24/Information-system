-- 人工确认后，在已执行007脚本的 postgraduate_mgmt 中仅执行一次。
-- 新增可空审查明细，不更改已有申报、材料和办理意见。旧历史明细为空。
-- 来源：研究生手册印刷页11、37—38、119—120、136、149—152、325（PDF页码各加8）。
-- 逐项清单是依据手册整理的课堂实施项，并非学校统一评分表。
ALTER TABLE m1_assessment_review ADD COLUMN details_json MEDIUMTEXT NULL;
