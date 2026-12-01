package com.lab.reservation.service.teaching;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.teaching.TeachingDTO;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.AvailableTeachingLab;
import com.lab.reservation.vo.teaching.TeachingSessionVO;

import java.util.List;

public interface TeachingService {

    TeachingCourseVO createCourse(TeachingDTO.CourseCreate request);

    TeachingCourseVO updateCourse(Long courseId, TeachingDTO.CourseUpdate request);

    TeachingCourseVO deactivateCourse(Long courseId);

    TeachingCourseVO activateCourse(Long courseId);

    TeachingCourseVO getCourse(Long courseId);

    PageResult<TeachingCourseVO> listCourses(TeachingDTO.CourseQuery query);

    TeachingSessionVO createSession(Long courseId, TeachingDTO.SessionCreate request);

    List<TeachingSessionVO> createSessionBatch(Long courseId, TeachingDTO.SessionBatchCreate request);

    PageResult<TeachingSessionVO> listSessions(TeachingDTO.SessionQuery query);

    TeachingSessionVO getSession(Long sessionId);

    RescheduleRequest submitReschedule(Long sessionId, RescheduleDTO.Create request);

    List<AvailableTeachingLab> availableLabs(Long sessionId, String date, String startTime, String endTime);
    void cancelSession(Long sessionId, String reason);
}
