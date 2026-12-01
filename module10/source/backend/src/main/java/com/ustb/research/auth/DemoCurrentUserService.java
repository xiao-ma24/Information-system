package com.ustb.research.auth;

import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;

/**
 * Local-development authentication stub.
 *
 * Replace this class with the DBA-provided cookie/session verifier during
 * integration. Controllers only depend on CurrentUserService.
 */
@Service
@Profile("standalone")
public class DemoCurrentUserService implements CurrentUserService {

    @Override
    public CurrentUser current() {
        return new CurrentUser(
                "E202600168",
                "TEACHER",
                "E202600168",
                "岳嘉澄",
                "计算机与通信工程学院",
                "计算机科学与技术系"
        );
    }
}
