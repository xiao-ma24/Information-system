package com.group13.postgraduate.modules.m1.repository;

import java.util.Optional;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorProfile;

public interface SupervisorRepository {
    SupervisorSearchResponse search(SupervisorSearchRequest query);
    SupervisorFilters filters();
    Optional<SupervisorProfile> findPublished(String teacherId);
}
