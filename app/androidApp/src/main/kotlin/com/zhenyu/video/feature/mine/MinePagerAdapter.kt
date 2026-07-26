package com.zhenyu.video.feature.mine

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

/**
 * 我的页 ViewPager2 Adapter。
 *
 * 承载 3 个 Tab：作品、收藏、喜欢。
 * 复用 [MineGridFragment] 展示双列 Grid 视频列表。
 *
 * @see MineGridFragment 视频 Grid 列表 Fragment
 */
class MinePagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    /** Tab 类型列表（顺序对应 Tab 顺序）。 */
    private val tabTypes = listOf(
        MineGridFragment.TYPE_WORKS,
        MineGridFragment.TYPE_FAVORITE,
        MineGridFragment.TYPE_LIKE
    )

    /**
     * 创建 Fragment。
     *
     * @param position 位置
     * @return Fragment 实例
     */
    override fun createFragment(position: Int): Fragment {
        return MineGridFragment.newInstance(tabTypes[position])
    }

    /**
     * 返回 Item 数量。
     *
     * @return Item 数量
     */
    override fun getItemCount(): Int = tabTypes.size

    /**
     * 获取指定位置的类型。
     *
     * @param position 位置
     * @return 类型字符串
     */
    fun getType(position: Int): String = tabTypes[position]
}
