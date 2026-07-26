package com.zhenyu.video

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import com.zhenyu.video.databinding.ActivityMainBinding
import com.zhenyu.video.feature.discover.DiscoverFragment
import com.zhenyu.video.feature.home.HomeFragment
import com.zhenyu.video.feature.mine.MineFragment
import com.zhenyu.video.feature.rank.RankFragment
import com.zhenyu.video.feature.search.SearchFragment

/**
 * 主 Activity，承载 5 大主页底部导航。
 *
 * 布局结构：[ActivityMainBinding]
 * - 顶部：Fragment 容器（[androidx.fragment.app.FragmentContainerView]）
 * - 底部：[com.google.android.material.bottomnavigation.BottomNavigationView]
 *
 * 通过 Fragment 事务切换 5 大页面，切换时保留 Fragment 实例，
 * 禁止重复创建，确保页面状态不丢失。
 *
 * 沉浸式适配：状态栏透明，内容延伸至状态栏下方。
 *
 * @see ActivityMainBinding ViewBinding 绑定类
 */
class MainActivity : AppCompatActivity() {

    /** ViewBinding 绑定实例，禁止 null，[onCreate] 中初始化。 */
    private lateinit var binding: ActivityMainBinding

    /** 当前显示的 Fragment，用于切换时隐藏上一个。 */
    private var currentFragment: Fragment? = null

    /**
     * 5 大主页 Fragment 缓存。
     *
     * 懒加载，首次切换时创建，后续复用，禁止重复创建。
     */
    private val homeFragment by lazy { HomeFragment() }
    private val discoverFragment by lazy { DiscoverFragment() }
    private val rankFragment by lazy { RankFragment() }
    private val searchFragment by lazy { SearchFragment() }
    private val mineFragment by lazy { MineFragment() }

    /**
     * Activity 创建入口。
     *
     * 步骤1：启用沉浸式状态栏（内容延伸至状态栏下方）。
     * 步骤2：初始化 ViewBinding。
     * 步骤3：配置底部导航栏点击监听。
     * 步骤4：默认选中首页。
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 步骤1：启用沉浸式状态栏
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // 步骤2：初始化 ViewBinding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 步骤3：配置底部导航栏
        binding.bottomNav.setOnItemSelectedListener { item ->
            val targetFragment = when (item.itemId) {
                R.id.tab_home -> homeFragment
                R.id.tab_discover -> discoverFragment
                R.id.tab_rank -> rankFragment
                R.id.tab_search -> searchFragment
                R.id.tab_mine -> mineFragment
                else -> return@setOnItemSelectedListener false
            }
            switchFragment(targetFragment)
            true
        }

        // 步骤4：默认选中首页（恢复状态时不再重复选中）
        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.tab_home
        }
    }

    /**
     * 切换 Fragment，保留实例，避免重复创建。
     *
     * 步骤1：如果目标 Fragment 已是当前显示的，直接返回。
     * 步骤2：开启 Fragment 事务。
     * 步骤3：隐藏当前 Fragment（如有）。
     * 步骤4：添加或显示目标 Fragment。
     * 步骤5：提交事务。
     *
     * @param target 要切换到的目标 Fragment
     */
    private fun switchFragment(target: Fragment) {
        // 步骤1：目标已显示，无需切换
        if (target === currentFragment) return

        // 步骤2：开启事务
        val transaction = supportFragmentManager.beginTransaction()

        // 步骤3：隐藏当前 Fragment
        currentFragment?.let { transaction.hide(it) }

        // 步骤4：添加或显示目标 Fragment
        if (target.isAdded) {
            transaction.show(target)
        } else {
            transaction.add(R.id.fragment_container, target, target.javaClass.simpleName)
        }

        // 步骤5：提交事务
        transaction.commitAllowingStateLoss()
        currentFragment = target
    }
}
