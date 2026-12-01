package com.group13.postgraduate.modules.m3.repository;

import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;

import java.util.*;

/** 只读课堂身份适配接口，后续可替换学籍/师资来源。 */
public interface M3Directory {
    List<Student> students();

    Optional<Student> student(String id);

    List<Scope> teacherScopes(String teacherId);

    List<Teacher> teachers();

    Optional<Teacher> teacher(String teacherId);
}
