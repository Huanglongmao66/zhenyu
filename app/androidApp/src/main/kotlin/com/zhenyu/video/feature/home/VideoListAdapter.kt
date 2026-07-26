package com.zhenyu.video.feature.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.zhenyu.video.core.imageloader.loadVideoCover
import com.zhenyu.video.core.utils.TimeUtils
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.ItemVideoCardBinding

/**
 * 视频列表 Adapter（阶段 1 临时版）。
 *
 * 基于 [ListAdapter] + [DiffUtil] 实现高效差异更新，避免整列表刷新闪烁。
 * 阶段 2+ 发现页/找片页/排行榜将复用本 Adapter 并扩展样式（双列 Grid、金银铜牌等）。
 *
 * 使用 [ItemVideoCardBinding] ViewBinding 注入 Item 视图，禁止 `findViewById`。
 * 图片加载使用 Coil（[coil.load]），自动处理占位图与圆角。
 *
 * @see Video 视频数据模型
 */
class VideoListAdapter : ListAdapter<Video, VideoListAdapter.VideoViewHolder>(DIFF) {

    /** Item 点击回调（点击进入播放页）。 */
    var onItemClick: ((Video) -> Unit)? = null

    /**
     * 创建 ViewHolder，注入 ViewBinding。
     *
     * @param parent 父容器
     * @param viewType 视图类型（本 Adapter 单类型）
     * @return ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VideoViewHolder(binding)
    }

    /**
     * 绑定数据到 ViewHolder。
     *
     * @param holder ViewHolder
     * @param position 列表位置
     */
    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * 视频 ViewHolder。
     *
     * @property binding Item ViewBinding
     */
    inner class VideoViewHolder(
        private val binding: ItemVideoCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * 绑定视频数据到视图。
         *
         * @param video 视频数据
         */
        fun bind(video: Video) {
            // 封面：Coil 加载，统一占位图/错误图
            binding.ivVideoCover.loadVideoCover(video.cover)
            // 时长：mm:ss 格式
            binding.tvVideoDuration.text = TimeUtils.formatPlayerTime(video.duration)
            // 标题
            binding.tvVideoTitle.text = video.title
            // 播放量：格式化为"万"单位
            binding.tvVideoPlayCount.text = formatPlayCount(video.playCount)
            // 点击事件
            binding.root.setOnClickListener { onItemClick?.invoke(video) }
        }

        /**
         * 格式化播放次数为友好显示。
         *
         * - < 10000：原始数字
         * - ≥ 10000：`x.x万`
         * - ≥ 100000000：`x.x亿`
         *
         * @param count 播放次数
         * @return 格式化字符串
         */
        private fun formatPlayCount(count: Long): String {
            return when {
                count >= 100_000_000L -> "${count / 10_000_000L / 10.0}亿播放"
                count >= 10_000L -> "${count / 1_000L / 10.0}万播放"
                else -> "${count}播放"
            }
        }
    }

    /** 列表差异计算回调，按视频 ID 判定唯一性。 */
    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Video>() {
            override fun areItemsTheSame(oldItem: Video, newItem: Video): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: Video, newItem: Video): Boolean =
                oldItem == newItem
        }
    }
}
