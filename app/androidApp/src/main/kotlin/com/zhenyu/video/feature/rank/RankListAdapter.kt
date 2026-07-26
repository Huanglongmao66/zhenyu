package com.zhenyu.video.feature.rank

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.zhenyu.video.R
import com.zhenyu.video.core.imageloader.loadVideoCover
import com.zhenyu.video.core.utils.TimeUtils
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.ItemRankVideoBinding

/**
 * 排行榜列表 Adapter。
 *
 * 基于 [ListAdapter] + [DiffUtil] 实现高效差异更新。
 * 前三名展示金银铜牌特殊样式，第 4 名及以后展示普通数字排名。
 *
 * 使用 [ItemRankVideoBinding] ViewBinding 注入 Item 视图。
 * 图片加载使用 Coil，自动处理占位图。
 *
 * 排名样式：
 * - 第 1 名：金色文字 + 金色背景
 * - 第 2 名：银色文字 + 银色背景
 * - 第 3 名：铜色文字 + 铜色背景
 * - 第 4+ 名：普通灰色文字
 *
 * @see Video 视频数据模型
 */
class RankListAdapter : ListAdapter<Video, RankListAdapter.RankViewHolder>(DIFF) {

    /** Item 点击回调（点击进入播放页）。 */
    var onItemClick: ((Video) -> Unit)? = null

    /**
     * 创建 ViewHolder，注入 ViewBinding。
     *
     * @param parent 父容器
     * @param viewType 视图类型
     * @return ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RankViewHolder {
        val binding = ItemRankVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RankViewHolder(binding)
    }

    /**
     * 绑定数据到 ViewHolder。
     *
     * @param holder ViewHolder
     * @param position 列表位置
     */
    override fun onBindViewHolder(holder: RankViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }

    /**
     * 排行榜 ViewHolder。
     *
     * @property binding Item ViewBinding
     */
    inner class RankViewHolder(
        private val binding: ItemRankVideoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * 绑定视频数据和排名到视图。
         *
         * @param video 视频数据
         * @param position 列表位置（从 0 开始，排名从 1 开始）
         */
        fun bind(video: Video, position: Int) {
            val rank = position + 1

            // 排名样式：前三名金银铜
            bindRankStyle(rank)

            // 封面：Coil 加载，统一占位图/错误图
            binding.ivRankCover.loadVideoCover(video.cover)

            // 时长
            binding.tvRankDuration.text = TimeUtils.formatPlayerTime(video.duration)

            // 标题
            binding.tvRankTitle.text = video.title

            // 作者
            binding.tvRankAuthor.text = video.author?.name ?: ""

            // 播放量
            binding.tvRankPlayCount.text = formatPlayCount(video.playCount)

            // 点击事件
            binding.root.setOnClickListener { onItemClick?.invoke(video) }
        }

        /**
         * 根据排名设置金银铜样式。
         *
         * @param rank 排名（从 1 开始）
         */
        private fun bindRankStyle(rank: Int) {
            val context = binding.root.context
            binding.tvRankIndex.text = rank.toString()

            when (rank) {
                1 -> {
                    binding.tvRankIndex.setTextColor(
                        ContextCompat.getColor(context, R.color.rank_gold)
                    )
                    binding.tvRankIndex.setBackgroundResource(R.drawable.bg_rank_gold)
                }
                2 -> {
                    binding.tvRankIndex.setTextColor(
                        ContextCompat.getColor(context, R.color.rank_silver)
                    )
                    binding.tvRankIndex.setBackgroundResource(R.drawable.bg_rank_silver)
                }
                3 -> {
                    binding.tvRankIndex.setTextColor(
                        ContextCompat.getColor(context, R.color.rank_bronze)
                    )
                    binding.tvRankIndex.setBackgroundResource(R.drawable.bg_rank_bronze)
                }
                else -> {
                    binding.tvRankIndex.setTextColor(
                        ContextCompat.getColor(context, R.color.text_secondary)
                    )
                    binding.tvRankIndex.background = null
                }
            }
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
