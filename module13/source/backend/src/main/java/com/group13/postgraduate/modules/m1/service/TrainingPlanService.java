package com.group13.postgraduate.modules.m1.service;

import com.group13.postgraduate.modules.m1.model.dto.PlanPreviewRequest;
import com.group13.postgraduate.modules.m1.model.entity.TrainingPlan;

/** Controller依赖业务接口，具体处理放在impl中。 */
public interface TrainingPlanService {
    TrainingPlan find(String id);
    TrainingPlan preview(PlanPreviewRequest input);
}
