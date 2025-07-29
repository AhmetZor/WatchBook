package com.example.watchbook.ui.common

import android.view.View
import androidx.core.view.isVisible
import androidx.paging.LoadState
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemLoadStateBinding

class LoadStateViewHolder(
    private val binding: ItemLoadStateBinding,
    retry: () -> Unit
) : RecyclerView.ViewHolder(binding.root) {

    init { 
        binding.retryButton.setOnClickListener { retry() } 
    }

    fun bind(loadState: LoadState) = with(binding) {
        progress.isVisible = loadState is LoadState.Loading
        errorGroup.isVisible = loadState is LoadState.Error
        
        if (loadState is LoadState.Error) {
            errorText.text = loadState.error.localizedMessage ?: "Unknown error occurred"
        }
    }
}