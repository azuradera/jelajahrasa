package com.bayu.jelajahrasa.ui.movie

import android.graphics.drawable.Drawable
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bayu.jelajahrasa.R
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import com.bayu.jelajahrasa.databinding.ItemMovieBinding
import com.bayu.jelajahrasa.util.buildTmdbPosterUrl
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

class MovieAdapter(
    private val onMovieClick: (MovieEntity) -> Unit
) : RecyclerView.Adapter<MovieAdapter.MovieViewHolder>() {

    private val movies = mutableListOf<MovieEntity>()

    fun submitList(newMovies: List<MovieEntity>) {
        movies.clear()
        movies.addAll(newMovies)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): MovieViewHolder {
        val binding = ItemMovieBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return MovieViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: MovieViewHolder,
        position: Int
    ) {
        holder.bind(movies[position])
    }

    override fun getItemCount(): Int = movies.size

    inner class MovieViewHolder(
        private val binding: ItemMovieBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(movie: MovieEntity) {
            binding.movieTitle.text = movie.title
            binding.movieRating.text = "★ ${String.format("%.1f", movie.voteAverage)}"

            val posterUrl = buildTmdbPosterUrl(movie.posterPath, "w500")

            if (posterUrl != null) {
                Log.d("PosterDiagnostic", "LOADING poster for '${movie.title}' [ID: ${movie.movieId}]: $posterUrl")
                Glide.with(binding.moviePoster)
                    .load(posterUrl)
                    .placeholder(R.drawable.bg_card)
                    .error(R.drawable.bg_card)
                    .fallback(R.drawable.bg_card)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .listener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean
                        ): Boolean {
                            Log.e("PosterDiagnostic", "FAILED poster for '${movie.title}' [ID: ${movie.movieId}]: ${e?.localizedMessage}")
                            return false
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean
                        ): Boolean {
                            Log.d("PosterDiagnostic", "SUCCESS poster for '${movie.title}' [ID: ${movie.movieId}] from $dataSource")
                            return false
                        }
                    })
                    .into(binding.moviePoster)
            } else {
                Log.w("PosterDiagnostic", "POSTER URL NOT AVAILABLE for '${movie.title}' [ID: ${movie.movieId}] (path: ${movie.posterPath})")
                Glide.with(binding.moviePoster).clear(binding.moviePoster)
                binding.moviePoster.setImageResource(R.drawable.bg_card)
            }

            binding.root.setOnClickListener {
                onMovieClick(movie)
            }
        }
    }
}
