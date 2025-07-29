package com.example.watchbook.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.watchbook.R
import com.example.watchbook.domain.model.Movie
import timber.log.Timber

class MovieStampAdapter(
    private val onClick: (Movie) -> Unit
) : PagingDataAdapter<Movie, MovieStampAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_movie_stamp_grid, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val movie = getItem(position)
        if (movie != null) {
            Timber.d("Binding movie at position $position: ${movie.title} (ID: ${movie.id})")
            holder.bind(movie)
        } else {
            Timber.w("Movie at position $position is null")
        }
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val poster = view.findViewById<ImageView>(R.id.poster)

        fun bind(item: Movie) {
            val imageUrl = "https://image.tmdb.org/t/p/w500${item.posterPath}"
            Timber.d("Loading image: $imageUrl for ${item.title}")
            
            // Coil load with error handling
            poster.load(imageUrl) {
                placeholder(R.drawable.ic_launcher_foreground) // Temporary placeholder
                error(R.drawable.ic_launcher_foreground) // Error placeholder
                listener(
                    onSuccess = { _, _ -> 
                        Timber.d("Image loaded successfully for ${item.title}")
                    },
                    onError = { _, error -> 
                        Timber.e("Failed to load image for ${item.title}: ${error.throwable?.message}")
                    }
                )
            }
            itemView.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Movie>() {
            override fun areItemsTheSame(a: Movie, b: Movie) = a.id == b.id
            override fun areContentsTheSame(a: Movie, b: Movie) = a == b
        }
    }
}
