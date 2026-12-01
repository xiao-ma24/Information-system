package com.ustb.asset.module3_lease.config;

import org.springframework.context.annotation.Configuration;

/**
 * 周转住房模块的 Web 配置
 * <p>
 * 原本是独立项目，带登录拦截器。并入本组系统后：
 * <ol>
 *   <li>去掉了登录拦截器 —— 本组系统统一不做登录鉴权，
 *       周转住房不应单独要求登录，否则与其他模块体验不一致。</li>
 *   <li>去掉了 CORS 配置 —— 统一使用 {@link com.ustb.asset.common.config.CorsConfig}。</li>
 * </ol>
 * <p>
 * 登录相关的类（AuthController / AuthService / AuthInterceptor / SysUser 等）
 * 仍然保留在代码中，只是不再强制拦截请求，
 * 便于课程答辩时说明「曾做过权限设计」。
 */
@Configuration
public class WebConfig {
    // 本模块无需额外的 Web 配置，CORS 与拦截器统一由 common 包管理
}