package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public AdminController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping("/users")
    public List<Dtos.User> users() {
        auth.require("admin.user");
        return repository.users();
    }
}
