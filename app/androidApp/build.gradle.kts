import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinSerialization)
}

repositories {
    google()
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(project(":app:shared"))

    // AndroidX 核心
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)

    // Jetpack Lifecycle / ViewModel / LiveData
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)

    // Jetpack Navigation
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // Android 原生 UI 组件
    implementation(libs.google.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.swiperefreshlayout)

    // 持久化
    implementation(libs.androidx.datastore.preferences)

    // 协程
    implementation(libs.kotlinx.coroutines.android)

    // 序列化
    implementation(libs.kotlinx.serialization.json)

    // 图片加载
    implementation(libs.coil)

    // 日志
    implementation(libs.timber)

    // 内存泄漏检测（仅 debug 包，T5-3；AppRefWatcher 通过反射调用，Release 无依赖也能编译）
    debugImplementation(libs.leakcanary.android)

    // 弹幕（DanmakuFlameMaster）
    implementation(libs.danmaku.flame.master)

    // OkHttp 网络层（接口请求、分片下载、拦截器）
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Media3 ExoPlayer（阶段 2 播放器，依赖提前引入便于阶段 1 集成 OkHttp datasource）
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.datasource)
    // Media3 Transformer（T4-12 视频裁剪/转码，替代 ffmpeg-kit）
    implementation(libs.media3.transformer)

    // 测试
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.testExt.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

android {
    namespace = "com.zhenyu.video"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.zhenyu.video"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // T5-12：环境隔离通用 BuildConfig 字段（默认值，会被各 buildType 覆盖）
        buildConfigField("String", "BASE_URL", "\"https://api.zhenyu.video/\"")
        buildConfigField("String", "VIDEO_CDN_BASE_URL", "\"https://cdn.zhenyu.video/\"")
        buildConfigField("boolean", "USE_MOCK", "false")
        buildConfigField("boolean", "ENABLE_LOGGING", "false")
        buildConfigField("String", "API_TOKEN", "\"\"")
        buildConfigField("String", "SIGN_KEY", "\"\"")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        debug {
            // T5-12：测试包环境隔离
            // applicationIdSuffix 允许测试包与正式包共存（FileProvider authorities 用 ${applicationId} 占位）
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // 测试环境：mock 数据 + 详细日志 + 测试域名
            buildConfigField("String", "BASE_URL", "\"https://api-dev.zhenyu.video/\"")
            buildConfigField("String", "VIDEO_CDN_BASE_URL", "\"https://cdn-dev.zhenyu.video/\"")
            buildConfigField("boolean", "USE_MOCK", "true")
            buildConfigField("boolean", "ENABLE_LOGGING", "true")
            buildConfigField("String", "API_TOKEN", "\"dev-token-placeholder\"")
            buildConfigField("String", "SIGN_KEY", "\"dev-sign-key-placeholder\"")
        }
        release {
            // T5-11：启用 R8 混淆 + 资源压缩（详见 proguard-rules.pro）
            isMinifyEnabled = true
            isShrinkResources = true
            // T5-12：正式环境：真实域名 + 关闭日志 + 真实密钥
            buildConfigField("String", "BASE_URL", "\"https://api.zhenyu.video/\"")
            buildConfigField("String", "VIDEO_CDN_BASE_URL", "\"https://cdn.zhenyu.video/\"")
            buildConfigField("boolean", "USE_MOCK", "false")
            buildConfigField("boolean", "ENABLE_LOGGING", "false")
            buildConfigField("String", "API_TOKEN", "\"prod-token-placeholder\"")
            buildConfigField("String", "SIGN_KEY", "\"prod-sign-key-placeholder\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        // T5-12：AGP 8.0+ 默认关闭 BuildConfig 生成，需显式开启
        buildConfig = true
    }
    lint {
        // Media3 大量 API 标记为 @UnstableApi，属正常使用模式，全局禁用该 lint 检查
        disable += "UnsafeOptInUsageError"
    }
}
