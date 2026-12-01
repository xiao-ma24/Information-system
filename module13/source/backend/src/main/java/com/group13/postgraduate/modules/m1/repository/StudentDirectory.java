package com.group13.postgraduate.modules.m1.repository;

import java.util.List;
import java.util.Optional;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;

public interface StudentDirectory {
    List<StudentReference> visibleTo(CurrentUser user);
    Optional<StudentReference> find(String studentId);
}
