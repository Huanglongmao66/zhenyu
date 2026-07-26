package com.zhenyu.video.feature.home

import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.zhenyu.video.R
import com.zhenyu.video.core.imageloader.loadAvatar
import com.zhenyu.video.core.utils.TimeUtils
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.ItemShortVideoBinding
import com.zhenyu.video.platform.player.PlayerManager

/**
 * 短视频 Feed ViewPager2 适配器。
 *
 * 管理 ViewPager2 中短视频的视图绑定、数据绑定、播放器切换。
 *
 * **播放策略**：
 * - 当前页：播放
 * - 相邻页：暂停
 * - 其他页：释放资源（仅保留 View）
 *
 * **手势交互**（T3-3）：
 * - 单击：播放/暂停
 * - 双击：点赞 + 动画
 * - 上下滑：ViewPager2 自动翻页
 *
 * @param videos 视频列表
 * @param onLikeAction 双击点赞回调
 * @param onCommentAction 点击评论回调
 */
class ShortVideoAdapter(
    private val videos: MutableList<Video> = mutableListOf()
) : RecyclerView.Adapter<ShortVideoAdapter.ShortVideoHolder>() {

    /** 当前播放位置。 */
    private var currentPosition: Int = -1

    /**
     * 视图持有者。
     *
     * @param binding ViewBinding
     */
    inner class ShortVideoHolder(
        val binding: ItemShortVideoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        /** 当前绑定的视频。 */
        var video: Video? = null

        /** 是否已点赞（本地状态）。 */
        var isLiked: Boolean = false

        /** 手势检测器：单击暂停/播放，双击点赞。 */
        private val gestureDetector = GestureDetector(
            binding.root.context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    // 单击：播放/暂停
                    if (PlayerManager.isPlaying.value) {
                        PlayerManager.pause()
                    } else {
                        PlayerManager.resume()
                    }
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    // 双击：点赞 + 动画
                    showLikeAnimation()
                    return true
                }
            }
        )

        init {
            // 手势触摸事件转发
            binding.playerViewShort.setOnTouchListener { _, event ->
                gestureDetector.onTouchEvent(event)
                true
            }
        }

        /**
         * 绑定视频数据。
         *
         * @param video 视频数据
         */
        fun bind(video: Video) {
            this.video = video
            // 作者名
            binding.tvAuthorName.text = video.author?.name ?: ""
            // 标题
            binding.tvVideoDesc.text = video.title
            // 话题标签
            binding.tvTags.text = video.tags.joinToString(" ") { "#$it" }
            // 点赞数
            isLiked = false
            binding.ivLike.setImageResource(R.drawable.ic_like)
            binding.tvLikeCount.text = formatCount(video.likeCount)
            // 评论数（mock）
            binding.tvCommentCount.text = formatCount(video.playCount / 10)
            // 收藏数（mock）
            binding.tvFavoriteCount.text = formatCount(video.likeCount / 3)
            // 分享数（mock）
            binding.tvShareCount.text = formatCount(video.playCount / 20)
            // 头像
            video.author?.avatar?.let { binding.ivAvatar.loadAvatar(it) }
        }

        /**
         * 绑定播放器到当前 PlayerView。
         */
        fun attachPlayer() {
            binding.playerViewShort.player = PlayerManager.getPlayer()
        }

        /**
         * 解绑播放器（不释放实例）。
         */
        fun detachPlayer() {
            binding.playerViewShort.player = null
        }

        /**
         * 更新进度条。
         *
         * @param position 当前位置（ms）
         * @param duration 总时长（ms）
         */
        fun updateProgress(position: Long, duration: Long) {
            if (duration <= 0) return
            val percent = ((position * 100 / duration).toInt()).coerceIn(0, 100)
            binding.pbShortProgress.progress = percent
        }

        /**
         * 播放指定视频。
         */
        fun play() {
            val v = video ?: return
            if (v.playUrl.isBlank()) return
            val mediaItem = MediaItem.Builder()
                .setUri(v.playUrl)
                .build()
            attachPlayer()
            PlayerManager.play(mediaItem)
        }

        /**
         * 显示双击点赞动画。
         */
        fun showLikeAnimation() {
            binding.ivLikeAnimation.alpha = 1f
            binding.ivLikeAnimation.scaleX = 0.5f
            binding.ivLikeAnimation.scaleY = 0.5f
            binding.ivLikeAnimation.animate()
                .scaleX(1.2f)
                .scaleY(1.2f)
                .alpha(0f)
                .setDuration(800)
                .start()
            if (!isLiked) {
                isLiked = true
                binding.ivLike.setImageResource(R.drawable.ic_like_red)
                video?.let {
                    // 更新本地点赞数
                    binding.tvLikeCount.text = formatCount(it.likeCount + 1)
                }
            }
        }
    }

    /**
     * 创建 ViewHolder。
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShortVideoHolder {
        val binding = ItemShortVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ShortVideoHolder(binding)
    }

    /**
     * 绑定数据。
     */
    override fun onBindViewHolder(holder: ShortVideoHolder, position: Int) {
        holder.bind(videos[position])
    }

    /**
     * 返回数据数量。
     */
    override fun getItemCount(): Int = videos.size

    /**
     * 视图回收时解绑播放器。
     */
    override fun onViewRecycled(holder: ShortVideoHolder) {
        super.onViewRecycled(holder)
        holder.detachPlayer()
    }

    /**
     * 设置当前播放位置（由 ViewPager2 页面切换回调）。
     *
     * @param position 新位置
     */
    fun setCurrentPosition(position: Int) {
        if (position == currentPosition) return
        currentPosition = position
        // 通知 ViewHolder 播放
        notifyItemChanged(position)
    }

    /**
     * 追加数据（分页加载）。
     *
     * @param newVideos 新视频列表
     */
    fun appendData(newVideos: List<Video>) {
        val start = videos.size
        videos.addAll(newVideos)
        notifyItemRangeInserted(start, newVideos.size)
    }

    /**
     * 替换全部数据（刷新）。
     *
     * @param newVideos 新视频列表
     */
    fun setData(newVideos: List<Video>) {
        videos.clear()
        videos.addAll(newVideos)
        currentPosition = -1
        notifyDataSetChanged()
    }

    /**
     * 获取指定位置的视频。
     */
    fun getVideo(position: Int): Video? {
        return videos.getOrNull(position)
    }

    /**
     * 格式化数字（万/亿）。
     */
    private fun formatCount(count: Long): String {
        return when {
            count >= 100_000_000 -> "${count / 100_000_000}.${(count % 100_000_000) / 10_000_000}亿"
            count >= 10_000 -> "${count / 10_000}.${(count % 10_000) / 1_000}万"
            else -> count.toString()
        }
    }
}
