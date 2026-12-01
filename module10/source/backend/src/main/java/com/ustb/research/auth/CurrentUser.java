package com.ustb.research.auth;

public record CurrentUser(
        String userId,
        String role,
        String businessId,
        String name,
        String college,
        String department
) {
}
