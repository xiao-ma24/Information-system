package com.group13.postgraduate.modules.m4.model.dto;

import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore;
import java.util.List;

public record MasterRetestDetails(MasterRetestApplication application, List<MasterRetestScore> scores) {}
