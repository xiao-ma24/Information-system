package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import java.util.function.Supplier;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;

public interface PersonalPlanRepository {
    List<RegisteredTrainingScheme> schemes();
    RegisteredTrainingScheme scheme(String id);
    RegisteredTrainingScheme register(SchemeDefinition definition, String actor);
    PersonalPlanRequest.Context context(String studentId);
    void context(String studentId, PersonalPlanRequest.Context context, String actor);
    <T> T withStudentLock(String studentId, Supplier<T> work);
    List<PersonalTrainingPlan> plans(String studentId);
    PersonalTrainingPlan find(String id);
    PersonalTrainingPlan create(StudentReference student, String teacher, String scheme, int version);
    void save(String id, PersonalPlanRequest content);
    void transition(String id, String status);
    void history(String id, CurrentUser actor, String action, String opinion);
    List<Map<String,Object>> history(String id);
}
