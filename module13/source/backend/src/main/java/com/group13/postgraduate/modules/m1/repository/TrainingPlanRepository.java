package com.group13.postgraduate.modules.m1.repository;

import com.group13.postgraduate.modules.m1.model.entity.TrainingPlan;

import java.util.Optional;

public interface TrainingPlanRepository {
    Optional<TrainingPlan> findById(String id);
}
