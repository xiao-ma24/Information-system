package com.m05.finance.auth;

import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 消费学籍系统跳转票据并建立财务系统会话。 */
@RestController
@Profile("!campus")
@RequestMapping("/api/auth")
public class SsoAuthController {

    private final FinanceRepository repository;
    private final SsoTicketService tickets;

    public SsoAuthController(FinanceRepository repository, SsoTicketService tickets) {
        this.repository = repository;
        this.tickets = tickets;
    }

    @PostMapping("/sso-login")
    public Map<String, Object> ssoLogin(@RequestBody Dtos.SsoTicketLoginReq req, HttpServletRequest request) {
        if (req == null || req.ticket() == null || req.ticket().isBlank()) {
            throw ApiException.bad("缺少跳转票据");
        }
        SsoTicketService.Ticket ticket = tickets.consume(req.ticket());
        Dtos.User user = repository.studentByNo(ticket.studentNo());
        if (user == null) {
            throw ApiException.notFound("票据对应的学生账号不存在");
        }
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(SessionCurrentUserService.SESSION_KEY, user.username());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", PasswordHasher.dummyToken(user.username()));
        result.put("user", user);
        result.put("returnUrl", ticket.returnUrl());
        result.put("redirect", "/bills?from=xj");
        return result;
    }
}
