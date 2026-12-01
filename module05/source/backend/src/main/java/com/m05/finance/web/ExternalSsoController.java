package com.m05.finance.web;

import com.m05.finance.auth.SsoTicketService;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学籍系统“未缴费提示 → 财务缴费页”跳转入口。
 * 学籍系统先用 X-API-Key 换取 5 分钟一次性 ticket，再把学生浏览器重定向到 redirectUrl。
 */
@RestController
@Profile("!campus")
@RequestMapping("/api/external/sso")
public class ExternalSsoController {

    private final FinanceRepository repository;
    private final SsoTicketService tickets;
    private final String apiKey;
    private final String frontendBaseUrl;

    public ExternalSsoController(FinanceRepository repository, SsoTicketService tickets,
                                 @Value("${app.external-api-key:}") String apiKey,
                                 @Value("${app.frontend-base-url:http://127.0.0.1:5173}") String frontendBaseUrl) {
        this.repository = repository;
        this.tickets = tickets;
        this.apiKey = apiKey;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @PostMapping("/ticket")
    public Dtos.SsoTicketResult createTicket(@RequestBody Dtos.SsoTicketReq req,
                                             @RequestHeader(value = "X-API-Key", required = false) String presentedKey) {
        if (!validKey(presentedKey)) {
            throw new ApiException(401, "外部接口凭证无效");
        }
        if (req == null || req.studentNo() == null || req.studentNo().isBlank()) {
            throw ApiException.bad("缺少学号");
        }
        Dtos.User student = repository.studentByNo(req.studentNo());
        if (student == null) {
            throw ApiException.notFound("学号不存在或不是学生账号");
        }
        String returnUrl = safeReturnUrl(req.returnUrl());
        String ticket = tickets.issue(student.no(), returnUrl);
        String base = frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;
        String redirectUrl = base + "/#/sso?ticket=" + ticket;
        if (returnUrl != null) {
            redirectUrl += "&returnUrl=" + URLEncoder.encode(returnUrl, StandardCharsets.UTF_8);
        }
        return new Dtos.SsoTicketResult(ticket, redirectUrl, returnUrl, SsoTicketService.ttlSeconds());
    }

    private String safeReturnUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String value = url.trim();
        if (value.length() > 300 || !(value.startsWith("http://") || value.startsWith("https://"))) {
            throw ApiException.bad("returnUrl 只支持 http/https 地址");
        }
        return value;
    }

    private boolean validKey(String presentedKey) {
        if (presentedKey == null || presentedKey.isBlank() || apiKey == null || apiKey.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(presentedKey.getBytes(StandardCharsets.UTF_8),
                apiKey.getBytes(StandardCharsets.UTF_8));
    }
}
