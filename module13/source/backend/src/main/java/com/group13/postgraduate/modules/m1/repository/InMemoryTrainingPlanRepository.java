package com.group13.postgraduate.modules.m1.repository;

import com.group13.postgraduate.modules.m1.model.entity.TrainingPlan;

import java.util.Map;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("in-memory")
public class InMemoryTrainingPlanRepository implements TrainingPlanRepository {
    private final Map<String, TrainingPlan> plans = Map.of(
            "example-plan-a", new TrainingPlan("example-plan-a", "M202441093",
                    "SEM", "2024", "小明同学个人培养计划", 30),
            "example-plan-b", new TrainingPlan("example-plan-b", "M202441094",
                    "SEM", "2024", "小红同学个人培养计划", 32));

    @Override
    public Optional<TrainingPlan> findById(String id) {
        return Optional.ofNullable(plans.get(id));
    }
}
