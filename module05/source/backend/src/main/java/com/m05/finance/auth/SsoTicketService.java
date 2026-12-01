package com.m05.finance.auth;

import com.m05.finance.common.ApiException;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * 学籍系统到财务缴费页的一次性票据：5 分钟有效、只能消费一次。
 * 生产可替换为 Redis 或统一身份认证的短时 ticket，接口形态保持不变。
 */
@Service
public class SsoTicketService {

    private static final int TTL_SECONDS = 300;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();

    public String issue(String studentNo, String returnUrl) {
        String ticket = randomToken();
        tickets.put(ticket, new Ticket(studentNo, returnUrl, System.currentTimeMillis() + TTL_SECONDS * 1000L));
        return ticket;
    }

    public Ticket consume(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            throw ApiException.bad("缺少学籍系统跳转票据");
        }
        Ticket value = tickets.remove(ticket);
        if (value == null || value.expiresAt() < System.currentTimeMillis()) {
            throw ApiException.bad("跳转票据无效或已过期，请从学籍系统重新进入");
        }
        return value;
    }

    public static int ttlSeconds() {
        return TTL_SECONDS;
    }

    private String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        StringBuilder builder = new StringBuilder();
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }

    public record Ticket(String studentNo, String returnUrl, long expiresAt) {
    }
}
