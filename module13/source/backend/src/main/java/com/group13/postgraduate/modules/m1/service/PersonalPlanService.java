package com.group13.postgraduate.modules.m1.service;
import java.util.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
public interface PersonalPlanService {
    List<Map<String,Object>> students();
    List<RegisteredTrainingScheme> schemes(String studentId);
    RegisteredTrainingScheme register(SchemeDefinition input);
    void context(String studentId,PersonalPlanRequest.Context input);
    List<Map<String,Object>> list(String studentId);
    Map<String,Object> detail(String id);
    Map<String,Object> create(PersonalPlanRequest.Create input);
    Map<String,Object> save(String id,PersonalPlanRequest input);
    Map<String,Object> act(String id,String action,PersonalPlanRequest.Action input);
}
