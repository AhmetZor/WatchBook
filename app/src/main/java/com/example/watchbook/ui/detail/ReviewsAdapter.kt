package com.example.watchbook.ui.detail

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.watchbook.databinding.ItemReviewBinding
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Review

class ReviewsAdapter : ListAdapter<Review, ReviewsAdapter.ReviewViewHolder>(ReviewDiffCallback()) {

    private var onToggle: (() -> Unit)? = null

    fun setOnToggleListener(listener: () -> Unit) {
        onToggle = listener
    }

    private val expandedItems = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {
        val binding = ItemReviewBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ReviewViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ReviewViewHolder(private val binding: ItemReviewBinding) : RecyclerView.ViewHolder(binding.root) {
        private val authorAvatar = binding.authorAvatar
        private val authorName = binding.authorName
        private val reviewDate = binding.reviewDate
        private val ratingContainer = binding.ratingContainer
        private val reviewRating = binding.reviewRating
        private val reviewContent = binding.reviewContent
        private val readMoreButton = binding.readMoreButton

        fun bind(review: Review) {
            val isExpanded = expandedItems.contains(review.id)
            
            authorName.text = review.authorDetails.getDisplayName()
            reviewDate.text = review.getFormattedDate()
            
            // Set avatar
            authorAvatar.load(review.authorDetails.getAvatarUrl()) {
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                crossfade(true)
            }
            
            // Set rating if available
            if (review.authorDetails.rating != null) {
                ratingContainer.visibility = View.VISIBLE
                reviewRating.text = String.format("%.1f", review.authorDetails.rating)
            } else {
                ratingContainer.visibility = View.GONE
            }
            
            // Handle content expansion with max lines consistent with layout (4 lines)
            if (isExpanded) {
                reviewContent.text = review.content
                reviewContent.maxLines = Integer.MAX_VALUE
                reviewContent.ellipsize = null
                readMoreButton.visibility = View.VISIBLE
                readMoreButton.text = "Show less"
                readMoreButton.setOnClickListener {
                    expandedItems.remove(review.id)
                    notifyItemChanged(bindingAdapterPosition)
                    onToggle?.invoke()
                }
            } else {
                reviewContent.text = review.getShortContent(280)
                reviewContent.maxLines = 4
                reviewContent.ellipsize = android.text.TextUtils.TruncateAt.END
                val isLong = review.content.length > 280
                readMoreButton.visibility = if (isLong) View.VISIBLE else View.GONE
                if (isLong) {
                    readMoreButton.text = "Read full review"
                    readMoreButton.setOnClickListener {
                        expandedItems.add(review.id)
                        notifyItemChanged(bindingAdapterPosition)
                        onToggle?.invoke()
                    }
                }
            }
        }
    }

    private class ReviewDiffCallback : DiffUtil.ItemCallback<Review>() {
        override fun areItemsTheSame(oldItem: Review, newItem: Review): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Review, newItem: Review): Boolean {
            return oldItem == newItem
        }
    }
}