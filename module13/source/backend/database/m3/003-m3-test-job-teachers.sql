-- 2026-11-30 用户授权构造虚拟数据：为旧内置测试岗位补齐已有教师。
-- 仅匹配原管理员负责、SEM/2024、test_data=TRUE 的两条 TEST 岗位；可重复执行。
-- 不修改申请状态、审批人、审批意见或已有结果；不覆盖已手工指定的负责老师。
UPDATE m3_job
SET owner_id = CASE id
    WHEN 'M3-TEST-JOB-TEACHING' THEN 'E202600001'
    WHEN 'M3-TEST-JOB-ADMIN' THEN 'E202600003'
END,
requirements = CASE
    WHEN id = 'M3-TEST-JOB-TEACHING'
        AND requirements = '虚构助教岗位：协助课程资料整理，管理员登记实际选聘和考评依据。'
    THEN '虚构助教岗位：协助课程资料整理，由李华老师审批申请，管理端登记考评依据。'
    WHEN id = 'M3-TEST-JOB-ADMIN'
        AND requirements = '虚构助管岗位：协助活动管理，津贴标准必须另有实际依据。'
    THEN '虚构助管岗位：协助活动管理，由王芳老师审批申请，津贴标准必须另有实际依据。'
    ELSE requirements
END
WHERE id IN ('M3-TEST-JOB-TEACHING', 'M3-TEST-JOB-ADMIN')
    AND owner_id = 'E202600002'
    AND unit_id = 'SEM' AND batch_id = '2024' AND test_data = TRUE;
