package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 财务收费岗使用的未缴费名单汇总，支持按学生/学院检索和“只看逾期”。 */
@RestController
@RequestMapping("/api/finance")
public class UnpaidStudentController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public UnpaidStudentController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping("/unpaid-students")
    public List<Dtos.UnpaidStudent> unpaidStudents(@RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "false") boolean overdueOnly) {
        auth.require("pay.manage");
        return repository.unpaidStudents(keyword, overdueOnly);
    }
}
