package com.zhenyu.video.feature.mine

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.FragmentMineGridBinding
import com.zhenyu.video.feature.home.VideoListAdapter
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch

/**
 * 我的页 - 视频 Grid 列表 Fragment（作品/收藏/喜欢 复用）。
 *
 * 使用双列 [GridLayoutManager] 展示视频列表，通过 [type] 参数区分类型。
 *
 * @see VideoListAdapter 视频列表 Adapter
 * @see StateView 状态页控制器
 */
class MineGridFragment : BaseFragment<FragmentMineGridBinding>() {

    /** 列表类型：works/favorite/like */
    private var type: String = TYPE_WORKS

    /** 视频列表 Adapter（双列 Grid 复用首页 Adapter）。 */
    private val adapter = VideoListAdapter()

    /** 状态页控制器。 */
    private lateinit var stateView: StateView

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentMineGridBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentMineGridBinding {
        return FragmentMineGridBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化 RecyclerView、状态页。
     *
     * @param view 根视图
     * @param savedInstanceState 保存的状态
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        type = arguments?.getString(ARG_TYPE) ?: TYPE_WORKS

        initRecyclerView()
        initStateView()

        // 阶段 2 骨架：展示占位空状态，后续接入真实数据
        stateView.showEmpty()
    }

    /**
     * 初始化 RecyclerView + GridLayoutManager + Adapter。
     */
    private fun initRecyclerView() {
        binding.rvMineGrid.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvMineGrid.adapter = adapter

        adapter.onItemClick = { video ->
            startActivity(
                com.zhenyu.video.feature.player.PlayerActivity.intent(requireContext(), video.id)
            )
        }
    }

    /**
     * 初始化状态页控制器。
     */
    private fun initStateView() {
        stateView = StateView(binding.flMineGridState)
    }

    companion object {
        /** Fragment 参数：列表类型。 */
        private const val ARG_TYPE = "arg_type"

        /** 类型：作品。 */
        const val TYPE_WORKS = "works"

        /** 类型：收藏。 */
        const val TYPE_FAVORITE = "favorite"

        /** 类型：喜欢。 */
        const val TYPE_LIKE = "like"

        /**
         * 创建实例。
         *
         * @param type 列表类型（[TYPE_WORKS]/[TYPE_FAVORITE]/[TYPE_LIKE]）
         * @return Fragment 实例
         */
        fun newInstance(type: String): MineGridFragment {
            return MineGridFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_TYPE, type)
                }
            }
        }
    }
}
