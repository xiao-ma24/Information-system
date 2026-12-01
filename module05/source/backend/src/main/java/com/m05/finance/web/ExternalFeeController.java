package com.m05.finance.web;

import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 面向学籍系统的只读接口：按学号判断学费/杂费是否全部结清。
 * 独立部署时使用 EXTERNAL_API_KEY 鉴别学籍系统调用。
 */
@RestController
@Profile("!campus")
@RequestMapping("/api/external")
public class ExternalFeeController {

    private final FinanceRepository repository;
    private final String apiKey;

    public ExternalFeeController(FinanceRepository repository,
                                 @Value("${app.external-api-key:}") String apiKey) {
        this.repository = repository;
        this.apiKey = apiKey;
    }

    @GetMapping("/students/{studentNo}/fee-status")
    public Dtos.FeeStatus feeStatus(@PathVariable String studentNo,
                                    @RequestHeader(value = "X-API-Key", required = false) String presentedKey) {
        if (!validKey(presentedKey)) {
            throw new ApiException(401, "外部接口凭证无效");
        }
        return repository.feeStatusByStudentNo(studentNo.trim());
    }

    private boolean validKey(String presentedKey) {
        if (presentedKey == null || presentedKey.isBlank() || apiKey == null || apiKey.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(presentedKey.getBytes(StandardCharsets.UTF_8),
                apiKey.getBytes(StandardCharsets.UTF_8));
    }
}
