package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.dto.Dtos;
import com.m05.finance.service.DemoDataService;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 演示数据准备：批量生成、逐条修改与删除；仅财务岗和系统管理员可用。 */
@RestController
@Profile("!campus")
@RequestMapping("/api/admin/demo")
public class DemoDataController {

    private final AuthSupport auth;
    private final DemoDataService demo;

    public DemoDataController(AuthSupport auth, DemoDataService demo) {
        this.auth = auth;
        this.demo = demo;
    }

    @GetMapping("/summary")
    public Dtos.DemoSummary summary() {
        auth.requireAny("admin.user", "pay.manage");
        return demo.summary();
    }

    @GetMapping("/students")
    public List<Dtos.DemoStudent> students() {
        auth.requireAny("admin.user", "pay.manage");
        return demo.students();
    }

    @GetMapping("/bills")
    public List<Dtos.Bill> bills() {
        auth.requireAny("admin.user", "pay.manage");
        return demo.bills();
    }

    @PostMapping("/generate")
    public Dtos.DemoSummary generate(@RequestBody(required = false) Dtos.DemoGenerateReq req) {
        auth.requireAny("admin.user", "pay.manage");
        int students = req == null || req.students() == null ? 3 : req.students();
        int bills = req == null || req.billsPerStudent() == null ? 3 : req.billsPerStudent();
        return demo.generate(students, bills);
    }

    @PutMapping("/bills/{id}")
    public Dtos.Bill updateBill(@PathVariable String id, @RequestBody Dtos.DemoBillUpdateReq req) {
        auth.requireAny("admin.user", "pay.manage");
        return demo.updateBill(id, req);
    }

    @DeleteMapping("/bills/{id}")
    public void deleteBill(@PathVariable String id) {
        auth.requireAny("admin.user", "pay.manage");
        demo.deleteBill(id);
    }

    @DeleteMapping("/students/{username}")
    public void deleteStudent(@PathVariable String username) {
        auth.requireAny("admin.user", "pay.manage");
        demo.deleteStudent(username);
    }
}
