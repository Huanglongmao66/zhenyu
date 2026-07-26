package com.zhenyu.video.core.imageloader

import android.widget.ImageView
import coil.load
import coil.request.ImageRequest
import com.zhenyu.video.R

/**
 * Coil 图片加载扩展工具。
 *
 * 封装统一的图片加载配置，包括占位图、错误图、圆角、淡入动画等，
 * 禁止业务代码直接调用 [ImageView.load] 裸配置，确保全站视觉一致。
 *
 * 使用方式：
 * ```
 * imageView.loadVideoCover(url)
 * imageView.loadAvatar(url)
 * ```
 *
 * 规范：
 * - 所有图片加载必须走本工具类扩展方法，禁止零散配置。
 * - 占位图/错误图/圆角统一配置，避免各页面风格不一致。
 * - 新增图片类型（如 Banner、头像、缩略图）需在本类新增对应扩展方法。
 */

/** 淡入动画时长（ms）。 */
private const val CROSSFADE_DURATION_MS = 200

/**
 * 加载视频封面图。
 *
 * 统一配置：
 * - 占位图：[R.drawable.bg_image_placeholder]
 * - 错误图：[R.drawable.bg_image_error]
 * - 淡入动画
 * - centerCrop 缩放
 *
 * @receiver [ImageView] 目标视图
 * @param url 图片 URL
 * @param builder 额外配置（可选）
 */
fun ImageView.loadVideoCover(
    url: String?,
    builder: (ImageRequest.Builder.() -> Unit)? = null
) {
    load(url) {
        placeholder(R.drawable.bg_image_placeholder)
        error(R.drawable.bg_image_error)
        crossfade(CROSSFADE_DURATION_MS)
        size(coil.size.Size.ORIGINAL)
        builder?.invoke(this)
    }
}

/**
 * 加载用户头像。
 *
 * 统一配置：
 * - 占位图：[R.drawable.bg_image_placeholder]（圆形裁剪）
 * - 错误图：[R.drawable.bg_image_error]
 * - 淡入动画
 * - circleCrop 圆形裁剪
 *
 * @receiver [ImageView] 目标视图
 * @param url 头像 URL
 * @param builder 额外配置（可选）
 */
fun ImageView.loadAvatar(
    url: String?,
    builder: (ImageRequest.Builder.() -> Unit)? = null
) {
    load(url) {
        placeholder(R.drawable.bg_image_placeholder)
        error(R.drawable.bg_image_error)
        crossfade(CROSSFADE_DURATION_MS)
        transformations(coil.transform.CircleCropTransformation())
        builder?.invoke(this)
    }
}

/**
 * 加载 Banner 图。
 *
 * 统一配置：
 * - 占位图：[R.drawable.bg_image_placeholder]
 * - 错误图：[R.drawable.bg_image_error]
 * - 淡入动画
 * - centerCrop 缩放
 *
 * @receiver [ImageView] 目标视图
 * @param url 图片 URL
 * @param builder 额外配置（可选）
 */
fun ImageView.loadBanner(
    url: String?,
    builder: (ImageRequest.Builder.() -> Unit)? = null
) {
    load(url) {
        placeholder(R.drawable.bg_image_placeholder)
        error(R.drawable.bg_image_error)
        crossfade(CROSSFADE_DURATION_MS)
        builder?.invoke(this)
    }
}
