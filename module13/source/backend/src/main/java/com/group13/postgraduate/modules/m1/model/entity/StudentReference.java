package com.group13.postgraduate.modules.m1.model.entity;

/** 当前来自本地课堂账号库；接入学籍主数据时替换StudentDirectory实现。 */
public record StudentReference(String studentId, String studentName, String unitId, String batchId) {}
