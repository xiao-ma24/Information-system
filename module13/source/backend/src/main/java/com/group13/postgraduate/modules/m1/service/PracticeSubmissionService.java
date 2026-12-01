package com.group13.postgraduate.modules.m1.service;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.PracticeMaterial;
import org.springframework.web.multipart.MultipartFile;

public interface PracticeSubmissionService {
    List<com.group13.postgraduate.modules.m1.model.entity.StudentReference> students();
    List<PracticeSubmissionResponse> list(String studentId);
    PracticeSubmissionResponse find(String id);
    PracticeSubmissionResponse create(PracticeSubmissionRequest input);
    PracticeSubmissionResponse update(String id, PracticeSubmissionRequest input);
    void delete(String id);
    PracticeSubmissionResponse submit(String id);
    PracticeSubmissionResponse review(String id, PracticeDecisionRequest input, boolean admin);
    PracticeMaterial upload(String id, String kind, MultipartFile file);
    void removeMaterial(String id, String materialId);
    record Download(PracticeMaterial metadata, byte[] bytes) {}
    Download download(String id, String materialId);
}
