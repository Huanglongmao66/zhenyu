package com.zhenyu.video

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform