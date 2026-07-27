package com.zhenyu.video

/**
 * KMP 跨平台声明：平台相关信息由各端 actual 实现。
 */
interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
