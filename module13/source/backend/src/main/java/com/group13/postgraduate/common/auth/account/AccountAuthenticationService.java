package com.group13.postgraduate.common.auth.account;

import com.group13.postgraduate.common.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class AccountAuthenticationService {
    private final AccountStore accounts;
    private final PasswordEncoder passwords;
    private final String missingAccountHash;

    public AccountAuthenticationService(AccountStore accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.missingAccountHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }

    public Authentication authenticate(Authentication input) {
        if (!accounts.available()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "ACCOUNT_STORE_UNAVAILABLE", "账号库尚未配置，请联系组内负责人");
        var account = accounts.findByUsername(input.getName()).orElse(null);
        String password = String.valueOf(input.getCredentials());
        boolean matches = passwords.matches(password, account == null ? missingAccountHash : account.passwordHash());
        if (account == null || !matches || !account.enabled()) throw new BadCredentialsException("账号或密码不正确");
        return UsernamePasswordAuthenticationToken.authenticated(account.user(), null, List.of());
    }
}
