package com.zhenyu.video.core.constants

/**
 * 项目全局常量统一入口。
 *
 * 汇总播放器、缓存、弹幕、网络、加密、手势、机型适配等全部硬性参数，
 * 业务代码禁止手写魔法值，必须引用本对象中的常量。
 *
 * 所有常量按模块内聚分组，每组用 `object` 子对象承载，便于 IDE 自动补全与维护。
 *
 * @see Player 播放器核心常量
 * @see Cache 离线缓存常量
 * @see Danmaku 弹幕常量
 * @see Network 网络常量
 * @see Crypto AES 加密常量
 * @see Gesture 手势交互常量
 * @see Device 机型适配常量
 * @see Anim 动画时长常量
 * @see Ui UI 尺寸常量
 */
object AppConstants {

    /** 调试开关。true=开启详细日志与调试功能；false=关闭敏感信息打印。 */
    const val DEBUG: Boolean = true

    /**
     * 播放器核心常量。
     *
     * 涵盖倍速档位、控制栏自动隐藏延时、异常重试次数、缓冲阈值、
     * 进度刷新间隔、记忆播放最小记录时长、视频显示模式。
     */
    object Player {
        /** 倍速档位：0.5x。 */
        const val SPEED_0_5: Float = 0.5f

        /** 倍速档位：0.75x。 */
        const val SPEED_0_75: Float = 0.75f

        /** 倍速档位：1.0x（默认）。 */
        const val SPEED_1_0: Float = 1.0f

        /** 倍速档位：1.25x。 */
        const val SPEED_1_25: Float = 1.25f

        /** 倍速档位：1.5x。 */
        const val SPEED_1_5: Float = 1.5f

        /** 倍速档位：2.0x。 */
        const val SPEED_2_0: Float = 2.0f

        /** 全部倍速档位列表，按从小到大排列。 */
        val SPEED_LIST: FloatArray = floatArrayOf(SPEED_0_5, SPEED_0_75, SPEED_1_0, SPEED_1_25, SPEED_1_5, SPEED_2_0)

        /** 控制栏自动隐藏延时（单位：ms，无操作后自动隐藏）。 */
        const val CONTROLLER_HIDE_DELAY: Long = 3000L

        /** 播放异常最大重试次数（单位：次，固定值 3）。 */
        const val MAX_RETRY: Int = 3

        /** 初始缓冲阈值（单位：ms，开始播放前最小缓冲时长）。 */
        const val BUFFER_THRESHOLD_INITIAL: Int = 1500

        /** 最大缓冲阈值（单位：ms，缓冲上限，避免占用过多内存）。 */
        const val BUFFER_THRESHOLD_MAX: Int = 5000

        /** 进度刷新间隔（单位：ms，Flow 定时推送播放进度）。 */
        const val PROGRESS_UPDATE_INTERVAL: Long = 50L

        /** 记忆播放最小记录时长（单位：ms，播放超过此时长才记录进度）。 */
        const val REMEMBER_PLAY_MIN_DURATION: Int = 3000

        /** 视频显示模式：原始比例（保持视频原始宽高比，不裁剪不拉伸）。 */
        const val SCALE_MODE_ORIGINAL: Int = 0

        /** 视频显示模式：16:9（强制 16:9 宽高比）。 */
        const val SCALE_MODE_16_9: Int = 1

        /** 视频显示模式：4:3（强制 4:3 宽高比）。 */
        const val SCALE_MODE_4_3: Int = 2

        /** 视频显示模式：全屏铺满（可能裁剪画面边缘）。 */
        const val SCALE_MODE_FULLSCREEN: Int = 3
    }

    /**
     * 离线缓存常量。
     *
     * 涵盖缓存根目录名、单视频分片大小、最大缓存空间、自动清理阈值、断点续传超时。
     */
    object Cache {
        /** 缓存根目录名（相对于应用缓存目录）。 */
        const val CACHE_DIR_NAME: String = "video_cache"

        /** 单视频分片大小（单位：Byte，2MB）。 */
        const val SLICE_SIZE: Int = 2 * 1024 * 1024

        /** 最大缓存空间（单位：Byte，5GB）。 */
        const val MAX_CACHE_SIZE: Long = 5L * 1024 * 1024 * 1024

        /** 缓存自动清理阈值（单位：Byte，4.5GB，达到后清理最早缓存）。 */
        const val AUTO_CLEAN_THRESHOLD: Long = 4500L * 1024 * 1024

        /** 断点续传超时（单位：s，分片下载最大超时）。 */
        const val RESUME_TIMEOUT: Int = 60
    }

    /**
     * 弹幕常量。
     *
     * 涵盖单屏最大数量、字号、默认透明度、行间距、渲染帧率、预加载偏移。
     */
    object Danmaku {
        /** 单屏最大弹幕数量（高端机，单位：条）。 */
        const val MAX_COUNT_HIGH: Int = 80

        /** 单屏最大弹幕数量（低端机，单位：条）。 */
        const val MAX_COUNT_LOW: Int = 40

        /** 弹幕字号：大（单位：sp）。 */
        const val TEXT_SIZE_LARGE: Int = 16

        /** 弹幕字号：中（单位：sp，默认）。 */
        const val TEXT_SIZE_NORMAL: Int = 14

        /** 弹幕字号：小（单位：sp）。 */
        const val TEXT_SIZE_SMALL: Int = 12

        /** 弹幕默认透明度（范围：0.0~1.0，1.0 为完全不透明）。 */
        const val DEFAULT_ALPHA: Float = 0.8f

        /** 弹幕行间距（单位：dp）。 */
        const val LINE_SPACING: Int = 25

        /** 弹幕渲染帧率：高端机（单位：fps）。 */
        const val FPS_HIGH: Int = 60

        /** 弹幕渲染帧率：低端机（单位：fps）。 */
        const val FPS_LOW: Int = 30

        /** 弹幕数据预加载偏移（单位：ms，提前加载此时长后的弹幕）。 */
        const val PRELOAD_OFFSET: Long = 5000L
    }

    /**
     * 网络常量。
     *
     * 涵盖普通接口超时、视频分片下载超时、重试间隔、连接池配置。
     */
    object Network {
        /** 普通接口超时（单位：s，API 请求最大超时）。 */
        const val API_TIMEOUT: Int = 15

        /** 视频分片下载超时（单位：s，流媒体下载最大超时）。 */
        const val SLICE_TIMEOUT: Int = 30

        /** 网络重试间隔（单位：ms，请求失败后等待重试的间隔）。 */
        const val RETRY_INTERVAL: Long = 2000L

        /** 连接池最大空闲连接数（单位：个）。 */
        const val MAX_IDLE_CONNECTIONS: Int = 5

        /** 空闲连接存活时间（单位：s）。 */
        const val KEEP_ALIVE_DURATION: Int = 60
    }

    /**
     * AES 加密常量。
     *
     * 涵盖加密模式、密钥长度、IV 长度、密钥过期时间、分片对齐大小。
     */
    object Crypto {
        /** 加密模式：AES-128-CBC（禁止 ECB）。 */
        const val ALGORITHM: String = "AES"

        /** 加密模式后缀：CBC。 */
        const val TRANSFORMATION: String = "AES/CBC/PKCS5Padding"

        /** 密钥长度（单位：Byte，128bit = 16Byte）。 */
        const val KEY_SIZE: Int = 16

        /** IV 偏移量长度（单位：Byte，固定 16 字节）。 */
        const val IV_SIZE: Int = 16

        /** 密钥过期时间（单位：h，24 小时后自动更新）。 */
        const val KEY_EXPIRE_HOURS: Int = 24

        /** 加密分片对齐大小（单位：Byte，AES 强制 16 字节对齐）。 */
        const val ALIGN_SIZE: Int = 16
    }

    /**
     * 手势交互常量。
     *
     * 涵盖最小滑动判定距离、亮度/音量调节灵敏度、点击事件最大判定时长。
     */
    object Gesture {
        /** 手势最小滑动判定距离（单位：dp，小于此距离不触发滑动）。 */
        const val MIN_SLIDE_DISTANCE: Int = 10

        /** 亮度/音量调节灵敏度（单位：变化值/dp，值越大调节越快）。 */
        const val SENSITIVITY: Float = 0.02f

        /** 点击事件最大判定时长（单位：ms，超过此时长视为长按而非点击）。 */
        const val CLICK_MAX_DURATION: Int = 200
    }

    /**
     * 机型适配常量。
     *
     * 涵盖低端机 CPU 核心数阈值、分区存储适配版本、后台播放权限适配版本、通知权限适配版本。
     */
    object Device {
        /** 低端机 CPU 核心数阈值（单位：核，≤此值判定为低端机）。 */
        const val LOW_END_CPU_CORES: Int = 4

        /** 分区存储适配版本（Android 10.0，[Build.VERSION_CODES.Q]）。 */
        const val SCOPED_STORAGE_VERSION: Int = 29

        /** 后台播放权限适配版本（Android 12.0，[Build.VERSION_CODES.S]）。 */
        const val BACKGROUND_PLAY_VERSION: Int = 31

        /** 通知运行时权限适配版本（Android 13.0，[android.os.Build.VERSION_CODES.TIRAMISU]）。 */
        const val POST_NOTIFICATIONS_VERSION: Int = 33
    }

    /**
     * 动画时长常量。
     *
     * 全局统一三档时长，禁止超过 [ANIM_SLOW]，禁止弹簧抖动动画。
     */
    object Anim {
        /** 动画快速时长（单位：ms，退场、点击反馈）。 */
        const val ANIM_FAST: Int = 200

        /** 动画标准时长（单位：ms，弹窗、控件显隐）。 */
        const val ANIM_NORMAL: Int = 250

        /** 动画慢速时长（单位：ms，渐变退场、呼吸动画）。 */
        const val ANIM_SLOW: Int = 300
    }

    /**
     * UI 尺寸常量。
     *
     * 涵盖圆角、间距档位，全局统一复用，禁止硬编码。
     */
    object Ui {
        /** 圆角：卡片（单位：dp）。 */
        const val CORNER_CARD: Int = 12

        /** 圆角：按钮（单位：dp）。 */
        const val CORNER_BUTTON: Int = 8

        /** 圆角：标签（单位：dp）。 */
        const val CORNER_TAG: Int = 4

        /** 间距：小（单位：dp）。 */
        const val SPACING_SMALL: Int = 10

        /** 间距：中（单位：dp）。 */
        const val SPACING_MEDIUM: Int = 15

        /** 间距：大（单位：dp）。 */
        const val SPACING_LARGE: Int = 20

        /** 最小触控区域（单位：dp，参考 Material 设计规范）。 */
        const val MIN_TOUCH_TARGET: Int = 48

        /** 播放页最大布局嵌套层级（单位：层，超过会过度绘制、掉帧）。 */
        const val MAX_LAYOUT_DEPTH: Int = 3
    }
}
