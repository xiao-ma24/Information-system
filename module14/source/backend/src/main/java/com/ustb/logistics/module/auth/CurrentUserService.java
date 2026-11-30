package com.ustb.logistics.module.auth;

/**
 * 当前用户入口 —— 全项目唯一。
 *
 * 按 DBA《接入通知》第 2 节的建议：
 *   各 Controller 只调用 current()，不在每个接口里重复解析令牌、查询用户表。
 *   集成时只需替换本接口的实现类，业务代码不用改动。
 */
public interface CurrentUserService {

    /**
     * 取当前登录用户。
     *
     * @throws com.ustb.logistics.common.BizException code=401 表示未登录或登录已过期
     */
    CurrentUser current();

    /** 可选身份：未登录时返回 null，不抛异常（用于「首页是否显示登录态」这类场景） */
    CurrentUser currentOrNull();
}
