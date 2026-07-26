package com.zhenyu.video.network

/**
 * Token 提供者接口。
 *
 * 解耦网络层与账户模块：网络拦截器通过本接口获取当前用户 Token，
 * 避免网络层直接依赖账户模块的具体实现。
 *
 * 实现方：
 * - 阶段 1：[MockTokenProvider] 提供 mock Token。
 * - 阶段 2+：账户模块实现真实 Token 持久化与刷新。
 */
fun interface TokenProvider {

    /**
     * 获取当前用户 Token。
     *
     * @return Token 字符串，未登录返回 null（拦截器将跳过 Token 头）。
     */
    fun getToken(): String?
}

/**
 * Mock Token 提供者（阶段 1 占位）。
 *
 * 返回固定 mock Token，阶段 2 接入账户模块后替换为真实实现。
 */
class MockTokenProvider : TokenProvider {
    /** @see TokenProvider.getToken */
    override fun getToken(): String? = "mock-token-stage1"
}

/**
 * 签名密钥提供者接口。
 *
 * 解耦网络签名拦截器与密钥管理模块，便于单元测试与后续动态密钥接入。
 */
fun interface SignKeyProvider {

    /**
     * 获取当前签名密钥（用于接口请求签名）。
     *
     * @return 签名密钥字符串，未配置返回 null（拦截器将跳过签名）。
     */
    fun getSignKey(): String?
}

/**
 * Mock 签名密钥提供者（阶段 1 占位）。
 */
class MockSignKeyProvider : SignKeyProvider {
    /** @see SignKeyProvider.getSignKey */
    override fun getSignKey(): String? = "mock-sign-key-stage1"
}
