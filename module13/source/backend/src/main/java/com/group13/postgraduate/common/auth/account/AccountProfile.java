package com.group13.postgraduate.common.auth.account;

public record AccountProfile(String name, String identifier, String department, String major,
        String phone, String roleName, String source) {}
