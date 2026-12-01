package com.group13.postgraduate.modules.m4.service;

import com.group13.postgraduate.modules.m4.model.dto.MasterRetestDetails;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestRequests;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import java.util.List;

public interface MasterRetestService {
    List<MasterRetestApplication> list(String unitId, String batchId);
    MasterRetestDetails detail(String unitId, String batchId, long id);
    MasterRetestDetails review(String unitId, String batchId, long id, MasterRetestRequests.Review input);
    MasterRetestDetails recordScore(String unitId, String batchId, long id, MasterRetestRequests.Score input);
}
