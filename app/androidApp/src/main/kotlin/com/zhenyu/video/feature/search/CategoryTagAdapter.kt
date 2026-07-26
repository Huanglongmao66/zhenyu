package com.zhenyu.video.feature.search

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.databinding.ItemCategoryTagBinding

/**
 * 分类标签 Adapter（用于找片页分类横向滚动列表）。
 *
 * 基于 [ListAdapter] + [DiffUtil] 实现高效差异更新。
 * 使用 [Chip] 作为分类标签样式，支持选中态。
 *
 * @see Category 分类数据模型
 */
class CategoryTagAdapter : ListAdapter<Category, CategoryTagAdapter.CategoryViewHolder>(DIFF) {

    /** 分类点击回调。 */
    var onCategoryClick: ((Category) -> Unit)? = null

    /** 当前选中的分类 ID。 */
    var selectedCategoryId: String? = null

    /**
     * 创建 ViewHolder。
     *
     * @param parent 父容器
     * @param viewType 视图类型
     * @return ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryTagBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding)
    }

    /**
     * 绑定数据到 ViewHolder。
     *
     * @param holder ViewHolder
     * @param position 位置
     */
    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * 分类 ViewHolder。
     *
     * @property binding Item ViewBinding
     */
    inner class CategoryViewHolder(
        private val binding: ItemCategoryTagBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * 绑定分类数据。
         *
         * @param category 分类
         */
        fun bind(category: Category) {
            val chip: Chip = binding.chipCategory
            chip.text = category.name
            chip.isChecked = category.id == selectedCategoryId

            chip.setOnClickListener {
                selectedCategoryId = category.id
                notifyDataSetChanged()
                onCategoryClick?.invoke(category)
            }
        }
    }

    /** 列表差异计算回调，按分类 ID 判定唯一性。 */
    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Category>() {
            override fun areItemsTheSame(oldItem: Category, newItem: Category): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: Category, newItem: Category): Boolean =
                oldItem == newItem
        }
    }
}
