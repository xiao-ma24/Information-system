-- M2 学位管理，MySQL 8.0.16+。在已选业务库中初始化。
-- 来源：统一版字典 G13 第123–142、228–326、453–468行；主键顺序取表归属总索引。
-- 共享申请、审批、学生、账号和附件仅保留引用字段。已有同名表时先核对结构。

CREATE TABLE IF NOT EXISTS `grad_thesis_case` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '阶段申请标识；关联 application.application_id；二期补充',
  `attachment_id` VARCHAR(50) NULL COMMENT '当前论文附件；关联统一附件服务 attachment_id；文件版本由附件服务管理。',
  `case_title` VARCHAR(500) NOT NULL COMMENT '论文题目；论文题目；保留学生提交的题名快照。',
  `stage` VARCHAR(50) NOT NULL COMMENT '业务阶段；业务阶段；使用dictionary_item，dictionary_code=thesis_case.stage；制度码待本校提供，不允许任意文本。送审 修改 答辩 上会 授位；二期补充',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）；本组仅维护当前业务记录，不维护学生主档。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；本表唯一标识，后端生成32位UUID；一学生可保留历史阶段记录。',
  PRIMARY KEY (`thesis_id`),
  KEY `ix_ref_1` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文阶段主记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_meeting` (
  `actual_count` INT NULL COMMENT '实到人数；保存实到人数，用于核对票数与有效表决条件。',
  `expected_count` INT NULL COMMENT '应到人数；保存会议应到人数，用于核对实到人数。',
  `meeting_at` DATETIME NULL COMMENT '会议时间；保存评定会议举行时间，供会议记录查询。',
  `meeting_id` VARCHAR(50) NOT NULL COMMENT '会议标识；本组生成32位唯一标识。',
  `meeting_notes` TEXT NULL COMMENT '会议情况；记录会议情况、议题和需留档的审议事项。',
  `meeting_session_no` VARCHAR(200) NULL COMMENT '会议届次；记录会议届次，供会议检索和决定文件核对。',
  PRIMARY KEY (`meeting_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位评定会议表';

CREATE TABLE IF NOT EXISTS `grad_defense_record` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '答辩申请；关联 application.application_id；二期补充',
  `assessment_score` DECIMAL(5,2) NULL COMMENT '答辩成绩；保存委员会给出的答辩成绩，供结论登记和材料审核。',
  `defense_at` DATETIME NULL COMMENT '答辩时间；答辩时间；二期补充',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；本表唯一标识，后端生成32位UUID；二期补充',
  `minutes_attachment_id` VARCHAR(50) NULL COMMENT '答辩纪要附件；关联统一附件服务 attachment_id；答辩纪要文件由附件服务管理。',
  `modification_opinion` TEXT NOT NULL COMMENT '答辩修改意见；保存委员会的修改要求，答辩结论要求修改时提供给学生。',
  `registered_at` DATETIME NOT NULL COMMENT '登记时间；服务器记录实际发生时间。',
  `registered_by` VARCHAR(50) NOT NULL COMMENT '登记人员；引用统一身份服务 user_id；不重复建立人员主档。',
  `result` VARCHAR(500) NULL COMMENT '答辩结论；答辩结论；结论码值待本校确认。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；关联 thesis_case.thesis_id；答辩针对当前论文阶段记录。',
  `venue` VARCHAR(255) NOT NULL COMMENT '答辩地点；保存本场答辩地点，随答辩安排通知学生和委员。',
  PRIMARY KEY (`defense_id`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文答辩记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_intake` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '送审申请标识；引用 application.application_id。 联合唯一：application_id+round_no。',
  `batch_code` VARCHAR(200) NOT NULL COMMENT '送审批次；学位办受理时确定送审批次，按批次汇总已受理论文和送审名单。',
  `decision` VARCHAR(50) NOT NULL COMMENT '受理结果；记录学位办的受理、退回或暂缓决定，对应 m2_intake.decision。',
  `handled_at` DATETIME NULL COMMENT '办理时间；由服务端记录受理操作时间，供排序及回执展示。',
  `handled_by` VARCHAR(50) NOT NULL COMMENT '办理人员；从登录身份记录受理经办人，供按批次查询及追溯。',
  `intake_id` VARCHAR(50) NOT NULL COMMENT '送审受理标识；本组生成32位唯一标识。',
  `round_no` INT NOT NULL COMMENT '受理轮次；同一 application_id+round_no 仅一条受理记录。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  PRIMARY KEY (`intake_id`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文送审受理表';

CREATE TABLE IF NOT EXISTS `grad_m2_predefense` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '前置申请标识；引用 application.application_id。',
  `attachment_id` VARCHAR(50) NULL COMMENT '预答辩附件；关联预答辩结论及相关文档，对应 m2_predefense.attachment_id。',
  `conclusion` VARCHAR(255) NOT NULL COMMENT '预答辩结论；记录博士预答辩结论，决定能否继续办理送审或需要修改复核。',
  `defense_at` DATETIME NULL COMMENT '预答辩时间；记录博士预答辩举行时间，随预答辩结论归档。',
  `opinion` TEXT NULL COMMENT '预答辩意见；记录预答辩评议和修改要求，供学生修改与复核。',
  `predefense_id` VARCHAR(50) NOT NULL COMMENT '预答辩标识；本组生成32位唯一标识。',
  `predefense_score` DECIMAL(5,2) NULL COMMENT '预答辩成绩或评价；记录预答辩评分，随本轮预答辩结论展示。',
  `predefense_venue` VARCHAR(255) NULL COMMENT '预答辩地点；记录预答辩地点，随预答辩安排展示。',
  `recorded_at` DATETIME NULL COMMENT '录入时间；由服务端记录预答辩结论录入时间。',
  `round_no` INT NOT NULL COMMENT '申请轮次；材料复用 application_material，按本申请、本轮次关联；不保存 predefense_materials 集合列。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  PRIMARY KEY (`predefense_id`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='博士预答辩记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_review_summary` (
  `approval_id` VARCHAR(50) NOT NULL COMMENT '汇总办理记录；引用 approval_record.approval_id；后续处理意见、经办人及时间由该记录取得，须属于本论文的当前汇总节点。',
  `review_round` INT NOT NULL COMMENT '评阅轮次；同一 thesis_id+review_round 仅一条汇总处理记录。',
  `route` VARCHAR(50) NOT NULL COMMENT '评阅汇总结果；记录同轮评阅汇总的去向，供后续办理判断进入下一环节、论文修改或复评。',
  `summary_id` VARCHAR(50) NOT NULL COMMENT '评阅汇总标识；本组生成32位唯一标识。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。 联合唯一：thesis_id+review_round。',
  PRIMARY KEY (`summary_id`),
  UNIQUE KEY `uq_1` (`thesis_id`, `review_round`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅轮次汇总表';

CREATE TABLE IF NOT EXISTS `grad_m2_revision` (
  `advisor_approval_id` VARCHAR(50) NULL COMMENT '本轮导师处理记录；引用 approval_record.approval_id；须属于本申请、本轮导师节点。逐项回应核对意见复用该记录。',
  `application_id` VARCHAR(50) NOT NULL COMMENT '修改申请标识；引用 application.application_id；原 revision_application_id 统一用本字段。首次正式提交前的草稿复核仍走原申请。 联合唯一：application_id+round_no。',
  `feedback` TEXT NULL COMMENT '总体修改反馈；记录学生对修改内容的说明，与当次修改稿一同提交。',
  `new_attachment_id` VARCHAR(50) NOT NULL COMMENT '修改稿固定版本附件；保存本轮修改稿的固定附件版本标识；替代原 revised_version_id，不再重复保存同一附件标识。',
  `original_attachment_id` VARCHAR(50) NOT NULL COMMENT '原论文版本标识；引用本轮对照的正式提交材料或上一轮正式修改稿。',
  `revision_id` VARCHAR(50) NOT NULL COMMENT '修改记录标识；本组生成32位唯一标识。',
  `revision_reason` TEXT NULL COMMENT '修改理由；记录学生修改原因，供导师和办理人员核对原意见及修改范围。',
  `round_no` INT NOT NULL COMMENT '修改申请轮次；application_id+round_no 联合唯一；退回重提重新取得本轮导师意见。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。 联合唯一：thesis_id+version_no。',
  `verification_approval_id` VARCHAR(50) NULL COMMENT '本轮核验处理记录；引用 approval_record.approval_id；须属于本申请、本轮核验节点。处理决定、意见及人员时间均读取该记录；通过前核对同轮导师同意。',
  `version_no` VARCHAR(40) NOT NULL COMMENT '正式修改版本号；同一 thesis_id+version_no 联合唯一；仅正式提交后记录。',
  PRIMARY KEY (`revision_id`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`),
  UNIQUE KEY `uq_2` (`thesis_id`, `version_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文正式修改记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_thesis_submission` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '业务申请标识；引用 application.application_id。',
  `attachment_id` VARCHAR(50) NOT NULL COMMENT '本轮论文附件；引用附件服务的固定版本；本轮申请材料通过 application_material 按申请及轮次关联。',
  `round_no` INT NOT NULL COMMENT '提交轮次；application_id+round_no 联合唯一；退回重提新增轮次，不覆盖旧材料。',
  `submitted_at` DATETIME NOT NULL COMMENT '本轮提交时间；服务器记录实际发生时间。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  `thesis_type_code` VARCHAR(100) NOT NULL COMMENT '论文类型；学生选择论文类型，系统按代码保存到正式答辩申请快照。',
  `title_en` VARCHAR(500) NULL COMMENT '英文题目；记录论文英文题名，随送审或答辩申请材料快照保存，供审核人查看。',
  `topic_source_code` VARCHAR(100) NOT NULL COMMENT '选题来源；学生选择论文选题来源，审核时读取提交轮次的记录。',
  PRIMARY KEY (`application_id`, `round_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文申请轮次快照表';

CREATE TABLE IF NOT EXISTS `grad_thesis_review` (
  `conclusion_attachment_id` VARCHAR(50) NULL COMMENT '评阅结论附件；关联专家提交的正式评阅结论附件，供评阅归档与授权查看。',
  `expert_group_code` VARCHAR(100) NULL COMMENT '专家分组代码；记录该专家本轮任务所属分组；不把专家名单存成集合列。',
  `expert_user_id` VARCHAR(50) NOT NULL COMMENT '专家用户标识；关联统一身份服务 user_id；外部专家账号由统一身份服务受控管理。',
  `opinion` TEXT NULL COMMENT '评阅意见；评阅意见；二期补充',
  `result` VARCHAR(500) NULL COMMENT '评阅结论；分配任务时可空；专家提交评阅意见时填写。结论码按本轮评阅规则选择。',
  `review_id` VARCHAR(50) NOT NULL COMMENT '评阅任务及意见标识；分配专家时生成；原 task_id 复用本字段。提交意见沿用同一标识。',
  `review_round` INT NOT NULL COMMENT '评阅轮次；评阅轮次；唯一约束：thesis_id+expert_user_id+review_round。',
  `reviewed_at` DATETIME NULL COMMENT '评阅时间；评阅完成时间。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；关联 thesis_case.thesis_id；同一论文按专家和评阅轮次保留历史。',
  `total_score` DECIMAL(5,2) NULL COMMENT '总评分；记录专家对该论文的总评分，供评阅结果汇总。',
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `uq_1` (`thesis_id`, `expert_user_id`, `review_round`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅意见表';

CREATE TABLE IF NOT EXISTS `grad_m2_defense_committee` (
  `committee_user_id` VARCHAR(50) NOT NULL COMMENT '委员用户标识；引用统一身份服务 user_id；不重复建立人员主档。',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；引用 defense_record.defense_id。',
  `duty_code` VARCHAR(100) NULL COMMENT '委员身份或职务；记录委员在该场答辩中的职务代码。',
  PRIMARY KEY (`defense_id`, `committee_user_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答辩委员关联表';

CREATE TABLE IF NOT EXISTS `grad_m2_degree_candidate` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '学位评定申请标识；引用 application.application_id。',
  `assessment_batch_code` VARCHAR(200) NULL COMMENT '评定批次；按批次组织学位评定候选材料和上会名单。',
  `candidate_id` VARCHAR(50) NOT NULL COMMENT '候选事项标识；本组生成32位唯一标识。',
  `candidate_review_result` VARCHAR(50) NULL COMMENT '审核结果；记录候选材料审核结果，决定列入上会名单、补充材料或暂缓。',
  `college_approval_id` VARCHAR(50) NULL COMMENT '学院审核记录；引用 approval_record.approval_id；学院审核意见取该记录，须与候选事项的申请及轮次一致。',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩依据标识；引用 defense_record.defense_id。',
  `degree_category_code` VARCHAR(100) NULL COMMENT '学位类别；引用本次办理的学位类别，供评定、授予及报盘核对。',
  `material_attachment_id` VARCHAR(50) NULL COMMENT '评定材料附件；引用附件服务的固定材料版本；材料须属于本学生本轮评定申请，上会时不得被后续上传覆盖。',
  `round_no` INT NOT NULL COMMENT '申请轮次；',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）。 联合唯一：student_id+assessment_batch_code。',
  PRIMARY KEY (`candidate_id`),
  UNIQUE KEY `uq_1` (`student_id`, `assessment_batch_code`),
  KEY `ix_ref_1` (`student_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位评定候选事项表';

CREATE TABLE IF NOT EXISTS `grad_m2_predefense_expert` (
  `predefense_expert_user_id` VARCHAR(50) NOT NULL COMMENT '专家用户标识；引用统一身份服务 user_id；不重复建立人员主档。',
  `predefense_id` VARCHAR(50) NOT NULL COMMENT '预答辩标识；引用 m2_predefense.predefense_id。',
  PRIMARY KEY (`predefense_id`, `predefense_expert_user_id`),
  FOREIGN KEY (`predefense_id`) REFERENCES `grad_m2_predefense` (`predefense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预答辩专家关联表';

CREATE TABLE IF NOT EXISTS `grad_m2_thesis_keyword` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '业务申请标识；与 round_no 共同引用 m2_thesis_submission(application_id,round_no)。 联合唯一：application_id+round_no+keyword。',
  `keyword` VARCHAR(200) NOT NULL COMMENT '关键词；一行一个关键词；同一申请轮次内去重，不新增 keywords 集合列。',
  `keyword_no` INT NOT NULL COMMENT '关键词序号；',
  `round_no` INT NOT NULL COMMENT '提交轮次；',
  PRIMARY KEY (`application_id`, `round_no`, `keyword_no`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`, `keyword`),
  FOREIGN KEY (`application_id`, `round_no`) REFERENCES `grad_m2_thesis_submission` (`application_id`, `round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文申请关键词表';

CREATE TABLE IF NOT EXISTS `grad_m2_review_item` (
  `item_code` VARCHAR(100) NOT NULL COMMENT '评阅项目代码；与 review_id 联合唯一；评分范围按本轮量表核验。',
  `item_id` VARCHAR(50) NOT NULL COMMENT '评阅分项标识；本组生成32位唯一标识。',
  `opinion` TEXT NULL COMMENT '分项意见；记录专家对单个评价项目的意见，对应 m2_review_item.opinion。',
  `review_id` VARCHAR(50) NOT NULL COMMENT '评阅标识；引用 thesis_review.review_id。 联合唯一：review_id+item_code。',
  `score` DECIMAL(5,2) NULL COMMENT '分项评分；记录单个评价项目的评分，保存前按本轮评分规则校验。',
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uq_1` (`review_id`, `item_code`),
  FOREIGN KEY (`review_id`) REFERENCES `grad_thesis_review` (`review_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅分项表';

CREATE TABLE IF NOT EXISTS `grad_m2_meeting_vote` (
  `abstain_count` INT NOT NULL COMMENT '弃权票数；记录该生弃权票数，与同意、反对票一并校验。',
  `against_count` INT NOT NULL COMMENT '反对票数；记录该生反对票数，供审议结果核对。',
  `agree_count` INT NOT NULL COMMENT '同意票数；与反对票、弃权票合计不得超过所关联会议的 actual_count。',
  `candidate_id` VARCHAR(50) NOT NULL COMMENT '候选事项标识；引用 m2_degree_candidate.candidate_id；学生及材料由候选事项取得。同场会议同一学生仅一条表决记录。',
  `decision` VARCHAR(50) NOT NULL COMMENT '会议评定结论；记录会议对该候选事项作出的结论；票数不能直接替代有效会议决定，授位登记引用本记录。',
  `meeting_id` VARCHAR(50) NOT NULL COMMENT '会议标识；引用 m2_meeting.meeting_id。 联合唯一：meeting_id+candidate_id。',
  `vote_id` VARCHAR(50) NOT NULL COMMENT '表决记录标识；本组生成32位唯一标识。',
  PRIMARY KEY (`vote_id`),
  UNIQUE KEY `uq_1` (`meeting_id`, `candidate_id`),
  FOREIGN KEY (`candidate_id`) REFERENCES `grad_m2_degree_candidate` (`candidate_id`),
  FOREIGN KEY (`meeting_id`) REFERENCES `grad_m2_meeting` (`meeting_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会议学生表决记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_revision_response` (
  `change_location` TEXT NOT NULL COMMENT '修改位置；记录修改稿页码、章节或段落。',
  `defense_id` VARCHAR(50) NULL COMMENT '原答辩意见标识；回应答辩修改要求时填写；与另外三个来源标识四选一。',
  `item_id` VARCHAR(50) NULL COMMENT '原评阅分项标识；逐项回应分项意见时填写；与 review_id、defense_id、predefense_id 四选一。',
  `predefense_id` VARCHAR(50) NULL COMMENT '原预答辩意见标识；回应预答辩修改要求时填写；与另外三个来源标识四选一。不再使用来源不明的 source_opinion_id。',
  `response_id` VARCHAR(50) NOT NULL COMMENT '逐项回应标识；本组生成32位唯一标识。',
  `response_text` TEXT NOT NULL COMMENT '逐项回应内容；记录针对该条原意见的修改说明。',
  `review_id` VARCHAR(50) NULL COMMENT '原评阅意见标识；与 item_id、defense_id、predefense_id 四选一；原意见必须属于本次修改的同一论文。',
  `revision_id` VARCHAR(50) NOT NULL COMMENT '修改记录标识；引用 m2_revision.revision_id。',
  `source_opinion_locator` TEXT NOT NULL COMMENT '原意见位置；标明所引用记录内的意见序号或段落。',
  PRIMARY KEY (`response_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`),
  FOREIGN KEY (`item_id`) REFERENCES `grad_m2_review_item` (`item_id`),
  FOREIGN KEY (`predefense_id`) REFERENCES `grad_m2_predefense` (`predefense_id`),
  FOREIGN KEY (`review_id`) REFERENCES `grad_thesis_review` (`review_id`),
  FOREIGN KEY (`revision_id`) REFERENCES `grad_m2_revision` (`revision_id`),
  CHECK ((review_id IS NOT NULL) + (item_id IS NOT NULL) + (defense_id IS NOT NULL) + (predefense_id IS NOT NULL) = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文修改逐项回应表';

CREATE TABLE IF NOT EXISTS `grad_degree_decision` (
  `decided_at` DATETIME NOT NULL COMMENT '决定时间；决定时间；二期补充',
  `decision` VARCHAR(50) NOT NULL COMMENT '授位结论；授位结论；二期补充',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；关联 defense_record.defense_id；二期补充',
  `degree_decision_id` VARCHAR(50) NOT NULL COMMENT '授位结论标识；本表唯一标识，后端生成32位UUID；二期补充',
  `document_attachment_id` VARCHAR(50) NOT NULL COMMENT '决定文件附件；关联统一附件服务 attachment_id；授位决定文件由附件服务管理。',
  `registered_at` DATETIME NOT NULL COMMENT '登记时间；实际录入时间；正式决定时间仍使用 decided_at，二者不互相替代。',
  `registered_by` VARCHAR(50) NOT NULL COMMENT '登记人员；引用统一身份服务 user_id；不重复建立人员主档。',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）；本组仅维护当前业务记录，不维护学生主档。',
  `vote_id` VARCHAR(50) NULL COMMENT '采用的会议表决记录；引用 m2_meeting_vote.vote_id；须与本表学生及答辩记录属于同一候选事项。',
  PRIMARY KEY (`degree_decision_id`),
  KEY `ix_ref_1` (`student_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`),
  FOREIGN KEY (`vote_id`) REFERENCES `grad_m2_meeting_vote` (`vote_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位授予结论表';

CREATE TABLE IF NOT EXISTS `grad_m2_reporting` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '报盘流程申请标识；引用 application.application_id。 联合唯一：application_id。',
  `degree_decision_id` VARCHAR(50) NOT NULL COMMENT '授位结论标识；引用 degree_decision.degree_decision_id；同一授予决定一份报盘记录。学生及学位类别通过该决定的关联依据取得。 联合唯一：degree_decision_id。',
  `payload` JSON NULL COMMENT '报盘填报信息；保存报盘草稿的业务载荷；正式提交时复制至本轮提交快照，不复制学生、成绩等权威主档。',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报盘申请标识；本组生成32位唯一标识。',
  `saved_at` DATETIME NULL COMMENT '保存时间；记录报盘草稿最后一次保存时间，供学生继续编辑。',
  PRIMARY KEY (`report_id`),
  UNIQUE KEY `uq_1` (`application_id`),
  UNIQUE KEY `uq_2` (`degree_decision_id`),
  FOREIGN KEY (`degree_decision_id`) REFERENCES `grad_degree_decision` (`degree_decision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位报盘草稿表';

CREATE TABLE IF NOT EXISTS `grad_m2_reporting_submission` (
  `confirmation_approval_id` VARCHAR(50) NULL COMMENT '本轮确认处理记录；引用 approval_record.approval_id；须为该报盘申请同轮确认节点。确认结果、意见、人员及时间均从该记录读取。',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报盘申请标识；引用 m2_reporting.report_id。',
  `round_no` INT NOT NULL COMMENT '报盘提交轮次；',
  `submitted_at` DATETIME NOT NULL COMMENT '本轮提交时间；服务器记录实际发生时间。',
  `submitted_snapshot` JSON NOT NULL COMMENT '提交信息快照；固化本轮报盘载荷和采用的权威数据；退回后重提新增轮次，原快照保留。',
  PRIMARY KEY (`report_id`, `round_no`),
  FOREIGN KEY (`report_id`) REFERENCES `grad_m2_reporting` (`report_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报盘提交版本表';
