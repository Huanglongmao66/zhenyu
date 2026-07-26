package com.zhenyu.video.core.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding

/**
 * Fragment 基类，封装 ViewBinding 绑定/解绑通用逻辑。
 *
 * 子类需实现 [inflateBinding] 提供具体的 ViewBinding 实例。
 * 绑定实例通过 [binding] 属性访问，在 [onDestroyView] 自动置空，避免内存泄漏。
 *
 * 使用方式：
 * ```
 * class HomeFragment : BaseFragment<FragmentHomeBinding>() {
 *     override fun inflateBinding(inflater, container) = FragmentHomeBinding.inflate(inflater, container, false)
 *     override fun onViewCreated(view, savedInstanceState) {
 *         super.onViewCreated(view, savedInstanceState)
 *         binding.tvTitle.text = "首页"
 *     }
 * }
 * ```
 *
 * @param VB ViewBinding 类型
 */
abstract class BaseFragment<VB : ViewBinding> : Fragment() {

    /** ViewBinding 绑定实例，仅在 View 存活期间可用（[onCreateView] ~ [onDestroyView]）。 */
    private var _binding: VB? = null
    protected val binding: VB get() = _binding ?: error("ViewBinding is null. Fragment view has been destroyed.")

    /**
     * 子类实现，提供具体的 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return ViewBinding 实例
     */
    abstract fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): VB

    /**
     * 创建 Fragment View，初始化 ViewBinding。
     */
    final override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = inflateBinding(inflater, container)
        return binding.root
    }

    /**
     * View 销毁时清理 ViewBinding，避免内存泄漏。
     */
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
