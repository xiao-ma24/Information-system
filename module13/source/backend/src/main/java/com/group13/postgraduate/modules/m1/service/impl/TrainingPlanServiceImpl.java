package com.group13.postgraduate.modules.m1.service.impl;

import com.group13.postgraduate.modules.m1.service.TrainingPlanService;
import com.group13.postgraduate.modules.m1.repository.TrainingPlanRepository;
import com.group13.postgraduate.modules.m1.model.dto.PlanPreviewRequest;
import com.group13.postgraduate.modules.m1.model.entity.TrainingPlan;

import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.AuthorizationService;
import com.group13.postgraduate.common.auth.BusinessModule;
import com.group13.postgraduate.common.auth.Permission;
import com.group13.postgraduate.common.auth.Role;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("in-memory")
public class TrainingPlanServiceImpl implements TrainingPlanService {
    private final TrainingPlanRepository plans;
    private final AuthorizationService authorization;

    public TrainingPlanServiceImpl(TrainingPlanRepository plans, AuthorizationService authorization) {
        this.plans = plans;
        this.authorization = authorization;
    }

    @Override
    public TrainingPlan find(String id) {
        authorization.requirePermission(Permission.TRAINING_PLAN_READ);
        var plan = plans.findById(id).orElseThrow(ApiException::notFound);
        // 归属、单位和批次从服务端记录取得，不能用请求参数替代。
        authorization.requireStudentRecordAccess(BusinessModule.M1,
                plan.studentId(), plan.unitId(), plan.batchId());
        return plan;
    }

    @Override
    public TrainingPlan preview(PlanPreviewRequest input) {
        authorization.requireRole(Role.ADMIN);
        authorization.requirePermission(Permission.TRAINING_PLAN_PREVIEW);
        authorization.requireStudentRecordAccess(BusinessModule.M1,
                input.studentId(), input.unitId(), input.batchId());
        // 此接口只演示校验和授权，不保存申请、不确认真实学生归属。
        return new TrainingPlan(null, input.studentId(), input.unitId(), input.batchId(),
                input.title(), input.requiredCredits());
    }
}
