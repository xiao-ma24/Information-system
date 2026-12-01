package com.group13.postgraduate.modules.m1.model.dto;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.entity.*;

public record StudentSupervisorState(boolean hasSupervisor, String teacherId, SupervisorProfile supervisor,
        List<SupervisorApplication> applications) {}
