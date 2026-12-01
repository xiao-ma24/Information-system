package com.group13.postgraduate.common.auth;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import com.group13.postgraduate.common.auth.account.AccountAuthenticationService;
import com.group13.postgraduate.common.auth.account.AccountStore;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import java.util.List;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;

@Configuration
public class SecurityConfiguration {
    @Bean
    AuthenticationManager authenticationManager(AccountAuthenticationService accounts) {
        return accounts::authenticate;
    }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityContextRepository securityContextRepository(Environment environment) {
        return environment.acceptsProfiles(Profiles.of("campus"))
                ? new RequestAttributeSecurityContextRepository() : new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() { return new HttpSessionCsrfTokenRepository(); }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrf) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrf)));
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ObjectMapper mapper,
            AuthenticationManager authenticationManager, SecurityContextRepository contexts,
            CsrfTokenRepository csrf, AccountStore accounts, Environment environment) throws Exception {
        boolean campusMode = environment.acceptsProfiles(Profiles.of("campus"));
        var trust = new AuthenticationTrustResolverImpl();
        http.authenticationManager(authenticationManager)
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(HttpMethod.GET, "/api/health", "/api/auth/csrf").permitAll();
                    if (campusMode) {
                        String[] frontend = {"/", "/index.html", "/assets/**"};
                        authorize.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                                .requestMatchers(HttpMethod.GET, frontend).permitAll()
                                .requestMatchers(HttpMethod.HEAD, frontend).permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/auth/login").denyAll();
                    } else {
                        authorize.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll();
                    }
                    authorize.anyRequest().authenticated();
                })
                .securityContext(context -> context.securityContextRepository(contexts).requireExplicitSave(true))
                .csrf(config -> config.csrfTokenRepository(csrf))
                .addFilterAfter(new AccountSessionRefreshFilter(accounts, mapper, campusMode), SecurityContextHolderFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .requestCache(cache -> cache.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) ->
                                writeError(mapper, response, 401, "UNAUTHENTICATED", "请先登录"))
                        .accessDeniedHandler((request, response, error) -> {
                            var auth = SecurityContextHolder.getContext().getAuthentication();
                            if (error instanceof CsrfException && request.getRequestURI().equals("/api/auth/login")) {
                                writeError(mapper, response, 403, "CSRF_INVALID", "请求校验已失效，请重新操作");
                            } else if (auth == null || trust.isAnonymous(auth)) {
                                writeError(mapper, response, 401, "UNAUTHENTICATED", "请先登录");
                            } else if (error instanceof CsrfException) {
                                writeError(mapper, response, 403, "CSRF_INVALID", "请求校验已失效，请重新操作");
                            } else {
                                writeError(mapper, response, 403, "FORBIDDEN", "无权办理此操作或访问该记录");
                            }
                        }));
        // 保留默认 CSRF 防护；前端先获取 /api/auth/csrf，再发送修改请求。
        return http.build();
    }

    private static void writeError(ObjectMapper mapper, HttpServletResponse response,
            int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), ApiResponse.error(code, message));
    }
}
