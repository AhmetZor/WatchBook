package com.example.watchbook.ui.detail

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Review

class ReviewsAdapter : ListAdapter<Review, ReviewsAdapter.ReviewViewHolder>(ReviewDiffCallback()) {

    private val expandedItems = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_review, parent, false)
        return ReviewViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ReviewViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val authorAvatar = itemView.findViewById<ImageView>(R.id.authorAvatar)
        private val authorName = itemView.findViewById<TextView>(R.id.authorName)
        private val reviewDate = itemView.findViewById<TextView>(R.id.reviewDate)
        private val ratingContainer = itemView.findViewById<LinearLayout>(R.id.ratingContainer)
        private val reviewRating = itemView.findViewById<TextView>(R.id.reviewRating)
        private val reviewContent = itemView.findViewById<TextView>(R.id.reviewContent)
        private val readMoreButton = itemView.findViewById<TextView>(R.id.readMoreButton)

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
            
            // Handle content expansion
            if (isExpanded || review.content.length <= 200) {
                reviewContent.text = review.content
                readMoreButton.visibility = View.GONE
            } else {
                reviewContent.text = review.getShortContent(200)
                readMoreButton.visibility = View.VISIBLE
                readMoreButton.setOnClickListener {
                    expandedItems.add(review.id)
                    notifyItemChanged(bindingAdapterPosition)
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