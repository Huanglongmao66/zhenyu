package com.zhenyu.video.core.base

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.viewbinding.ViewBinding

/**
 * Activity 基类，封装 ViewBinding 绑定、沉浸式状态栏、生命周期通用逻辑。
 *
 * 子类需实现 [inflateBinding] 提供具体的 ViewBinding 实例。
 * 绑定实例通过 [binding] 属性访问，在 [onDestroy] 自动置空，避免内存泄漏。
 *
 * 职责：
 * - 启用沉浸式状态栏（内容延伸至状态栏下方）。
 * - 注入 ViewBinding，禁止 `findViewById`。
 * - 生命周期日志、权限请求封装（阶段 1 完善）。
 *
 * 使用方式：
 * ```
 * class MainActivity : BaseActivity<ActivityMainBinding>() {
 *     override fun inflateBinding(inflater, container) = ActivityMainBinding.inflate(inflater)
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *         binding.bottomNav.setOnItemSelectedListener { ... }
 *     }
 * }
 * ```
 *
 * @param VB ViewBinding 类型
 */
abstract class BaseActivity<VB : ViewBinding> : AppCompatActivity() {

    /** ViewBinding 绑定实例，仅在 Activity 存活期间可用。 */
    private var _binding: VB? = null
    protected val binding: VB get() = _binding ?: error("ViewBinding is null. Activity has been destroyed.")

    /**
     * 子类实现，提供具体的 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @return ViewBinding 实例
     */
    abstract fun inflateBinding(inflater: android.view.LayoutInflater): VB

    /**
     * Activity 创建入口。
     *
     * 步骤1：启用沉浸式状态栏。
     * 步骤2：初始化 ViewBinding。
     * 步骤3：子类可覆盖 [onCreateView] 做进一步初始化。
     */
    final override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 步骤1：启用沉浸式状态栏
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // 步骤2：初始化 ViewBinding
        _binding = inflateBinding(layoutInflater)
        setContentView(binding.root)

        // 步骤3：子类初始化
        onCreateView(savedInstanceState)
    }

    /**
     * 子类覆盖，做进一步的 View 初始化（如设置监听、订阅 ViewModel）。
     *
     * @param savedInstanceState 保存的状态
     */
    protected abstract fun onCreateView(savedInstanceState: Bundle?)

    /**
     * Activity 销毁时清理 ViewBinding，避免内存泄漏。
     */
    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
