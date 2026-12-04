package com.bayu.jelajahrasa.ui.detail

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bayu.jelajahrasa.JelajahRasaApp
import com.bayu.jelajahrasa.R
import com.bayu.jelajahrasa.databinding.FragmentMovieDetailBinding
import com.bayu.jelajahrasa.model.CollectionType
import com.bayu.jelajahrasa.ui.collection.CollectionViewModel
import com.bayu.jelajahrasa.ui.collection.CollectionViewModelFactory
import com.bayu.jelajahrasa.ui.collection.SharedCollectionEventViewModel
import com.bayu.jelajahrasa.util.showDeleteConfirmationDialog
import com.bumptech.glide.Glide
import kotlinx.coroutines.launch

class MovieDetailFragment : Fragment(R.layout.fragment_movie_detail) {

    private var _binding: FragmentMovieDetailBinding? = null
    private val binding get() = _binding!!

    private val detailViewModel: MovieDetailViewModel by viewModels {
        val app = requireActivity().application as JelajahRasaApp
        MovieDetailViewModelFactory(app.movieRepository)
    }

    private val collectionViewModel: CollectionViewModel by viewModels {
        val app = requireActivity().application as JelajahRasaApp

        CollectionViewModelFactory(
            collectionRepository = app.collectionRepository,
            authRepository = app.authRepository
        )
    }

    private val sharedCollectionEventViewModel: SharedCollectionEventViewModel by activityViewModels()

    private var currentMovieId = -1
    private var lastCheckedMovieId = -1
    private var wasProcessing = false

    private var inWatchlist = false
    private var isWatched = false
    private var isFavorite = false

    private var pendingActionMessage: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentMovieDetailBinding.bind(view)

        currentMovieId = requireArguments().getInt("movieId", -1)

        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }

        setupCollectionButtons()
        observeMovieDetails()
        observeCollectionOperations()

        detailViewModel.loadMovieDetails(currentMovieId)
    }

    private fun setupCollectionButtons() {
        binding.addWatchlistButton.setOnClickListener {
            toggleCollection(CollectionType.WATCHLIST, inWatchlist)
        }

        binding.addWatchedButton.setOnClickListener {
            toggleCollection(CollectionType.WATCHED, isWatched)
        }

        binding.addFavoriteButton.setOnClickListener {
            toggleCollection(CollectionType.FAVORITE, isFavorite)
        }
    }

    private fun toggleCollection(
        type: CollectionType,
        alreadyAdded: Boolean
    ) {
        val movie = detailViewModel.uiState.value.movie ?: return

        if (alreadyAdded) {
            val categoryName = when (type) {
                CollectionType.WATCHLIST -> "Nonton Nanti"
                CollectionType.WATCHED -> "Sudah Ditonton"
                CollectionType.FAVORITE -> "Favorit"
            }
            requireContext().showDeleteConfirmationDialog(
                message = "Apakah Anda yakin ingin menghapus film ini dari $categoryName?"
            ) {
                pendingActionMessage = when (type) {
                    CollectionType.WATCHLIST -> "Berhasil dihapus dari Nonton Nanti"
                    CollectionType.WATCHED -> "Berhasil dihapus dari Sudah Ditonton"
                    CollectionType.FAVORITE -> "Berhasil dihapus dari Favorit"
                }
                collectionViewModel.removeFromCollection(
                    movieId = movie.id,
                    type = type
                )
            }
        } else {
            pendingActionMessage = when (type) {
                CollectionType.WATCHLIST -> "Berhasil ditambahkan ke Nonton Nanti"
                CollectionType.WATCHED -> "Berhasil ditandai sudah ditonton"
                CollectionType.FAVORITE -> "Berhasil ditambahkan ke Favorit"
            }
            collectionViewModel.addMovieDetailToCollection(
                movie = movie,
                type = type
            )
        }
    }

    private fun observeMovieDetails() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                detailViewModel.uiState.collect { state ->
                    val showSkeleton = state.isLoading && state.movie == null
                    binding.detailSkeleton.shimmerDetailContainer.visibility =
                        if (showSkeleton) View.VISIBLE else View.GONE

                    if (showSkeleton) {
                        binding.detailSkeleton.shimmerDetailContainer.startShimmer()
                    } else {
                        binding.detailSkeleton.shimmerDetailContainer.stopShimmer()
                    }

                    binding.detailLoading.visibility = View.GONE

                    state.movie?.let { movie ->
                        binding.movieTitle.text = movie.title
                        binding.movieTagline.text = movie.tagline.orEmpty()

                        binding.movieRating.text = getString(
                            R.string.detail_rating,
                            movie.voteAverage
                        )

                        binding.movieReleaseDate.text = getString(
                            R.string.detail_release_date,
                            movie.releaseDate?.takeIf { it.isNotBlank() }
                                ?: getString(R.string.detail_unknown)
                        )

                        binding.movieRuntime.text = movie.runtime?.let {
                            getString(R.string.detail_runtime, it)
                        } ?: ""

                        binding.movieGenres.text = movie.genres.joinToString(", ") {
                            it.name
                        }

                        binding.movieOverview.text =
                            movie.overview.ifBlank {
                                getString(R.string.detail_overview_empty)
                            }

                        Glide.with(this@MovieDetailFragment)
                            .load(movie.backdropPath?.let {
                                "https://image.tmdb.org/t/p/w780$it"
                            })
                            .centerCrop()
                            .into(binding.movieBackdrop)

                        Glide.with(this@MovieDetailFragment)
                            .load(movie.posterPath?.let {
                                "https://image.tmdb.org/t/p/w500$it"
                            })
                            .centerCrop()
                            .into(binding.moviePoster)

                        if (lastCheckedMovieId != movie.id) {
                            lastCheckedMovieId = movie.id
                            refreshCollectionStatus(movie.id)
                        }
                    }

                    val collectionError =
                        collectionViewModel.uiState.value.errorMessage

                    val errorMessage = collectionError ?: state.errorMessage

                    binding.detailError.visibility =
                        if (errorMessage != null) View.VISIBLE else View.GONE

                    binding.detailError.text = errorMessage.orEmpty()
                }
            }
        }
    }

    private fun refreshCollectionStatus(movieId: Int) {
        collectionViewModel.checkCollection(
            movieId,
            CollectionType.WATCHLIST
        ) {
            inWatchlist = it
            updateCollectionButtons()
        }

        collectionViewModel.checkCollection(
            movieId,
            CollectionType.WATCHED
        ) {
            isWatched = it
            updateCollectionButtons()
        }

        collectionViewModel.checkCollection(
            movieId,
            CollectionType.FAVORITE
        ) {
            isFavorite = it
            updateCollectionButtons()
        }
    }

    private fun updateCollectionButtons() {
        val currentBinding = _binding ?: return
        val context = context ?: return

        val primaryColor = ContextCompat.getColor(context, R.color.theme_primary)
        val onPrimaryColor = ContextCompat.getColor(context, R.color.theme_on_primary)
        val watchlistInactiveColor = ContextCompat.getColor(context, R.color.btn_watchlist_inactive)

        val secondaryColor = ContextCompat.getColor(context, R.color.theme_secondary)
        val onSecondaryColor = ContextCompat.getColor(context, R.color.theme_on_secondary)
        val watchedInactiveColor = ContextCompat.getColor(context, R.color.btn_watched_inactive)

        val tertiaryColor = ContextCompat.getColor(context, R.color.theme_tertiary)
        val onTertiaryColor = ContextCompat.getColor(context, R.color.theme_on_tertiary)
        val favoriteInactiveColor = ContextCompat.getColor(context, R.color.btn_favorite_inactive)

        val cardColor = ContextCompat.getColor(context, R.color.theme_card)
        val strokeWidthPx = (2 * resources.displayMetrics.density).toInt()

        // 1. Watchlist Button
        currentBinding.addWatchlistButton.text = getString(
            if (inWatchlist) R.string.collection_remove_watchlist else R.string.collection_add_watchlist
        )
        if (inWatchlist) {
            currentBinding.addWatchlistButton.backgroundTintList = android.content.res.ColorStateList.valueOf(primaryColor)
            currentBinding.addWatchlistButton.setTextColor(onPrimaryColor)
            currentBinding.addWatchlistButton.strokeColor = android.content.res.ColorStateList.valueOf(primaryColor)
            currentBinding.addWatchlistButton.strokeWidth = strokeWidthPx
            currentBinding.addWatchlistButton.iconTint = android.content.res.ColorStateList.valueOf(onPrimaryColor)
        } else {
            currentBinding.addWatchlistButton.backgroundTintList = android.content.res.ColorStateList.valueOf(cardColor)
            currentBinding.addWatchlistButton.setTextColor(watchlistInactiveColor)
            currentBinding.addWatchlistButton.strokeColor = android.content.res.ColorStateList.valueOf(watchlistInactiveColor)
            currentBinding.addWatchlistButton.strokeWidth = strokeWidthPx
            currentBinding.addWatchlistButton.iconTint = android.content.res.ColorStateList.valueOf(watchlistInactiveColor)
        }

        // 2. Watched Button
        currentBinding.addWatchedButton.text = getString(
            if (isWatched) R.string.collection_remove_watched else R.string.collection_add_watched
        )
        if (isWatched) {
            currentBinding.addWatchedButton.backgroundTintList = android.content.res.ColorStateList.valueOf(secondaryColor)
            currentBinding.addWatchedButton.setTextColor(onSecondaryColor)
            currentBinding.addWatchedButton.strokeColor = android.content.res.ColorStateList.valueOf(secondaryColor)
            currentBinding.addWatchedButton.strokeWidth = strokeWidthPx
            currentBinding.addWatchedButton.iconTint = android.content.res.ColorStateList.valueOf(onSecondaryColor)
        } else {
            currentBinding.addWatchedButton.backgroundTintList = android.content.res.ColorStateList.valueOf(cardColor)
            currentBinding.addWatchedButton.setTextColor(watchedInactiveColor)
            currentBinding.addWatchedButton.strokeColor = android.content.res.ColorStateList.valueOf(watchedInactiveColor)
            currentBinding.addWatchedButton.strokeWidth = strokeWidthPx
            currentBinding.addWatchedButton.iconTint = android.content.res.ColorStateList.valueOf(watchedInactiveColor)
        }

        // 3. Favorite Button
        currentBinding.addFavoriteButton.text = getString(
            if (isFavorite) R.string.collection_remove_favorite else R.string.collection_add_favorite
        )
        if (isFavorite) {
            currentBinding.addFavoriteButton.backgroundTintList = android.content.res.ColorStateList.valueOf(tertiaryColor)
            currentBinding.addFavoriteButton.setTextColor(onTertiaryColor)
            currentBinding.addFavoriteButton.strokeColor = android.content.res.ColorStateList.valueOf(tertiaryColor)
            currentBinding.addFavoriteButton.strokeWidth = strokeWidthPx
            currentBinding.addFavoriteButton.iconTint = android.content.res.ColorStateList.valueOf(onTertiaryColor)
        } else {
            currentBinding.addFavoriteButton.backgroundTintList = android.content.res.ColorStateList.valueOf(cardColor)
            currentBinding.addFavoriteButton.setTextColor(favoriteInactiveColor)
            currentBinding.addFavoriteButton.strokeColor = android.content.res.ColorStateList.valueOf(favoriteInactiveColor)
            currentBinding.addFavoriteButton.strokeWidth = strokeWidthPx
            currentBinding.addFavoriteButton.iconTint = android.content.res.ColorStateList.valueOf(favoriteInactiveColor)
        }
    }

    private fun observeCollectionOperations() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                collectionViewModel.uiState.collect { state ->
                    binding.addWatchlistButton.isEnabled = !state.isProcessing
                    binding.addWatchedButton.isEnabled = !state.isProcessing
                    binding.addFavoriteButton.isEnabled = !state.isProcessing

                    val detailError = detailViewModel.uiState.value.errorMessage
                    val errorMessage = state.errorMessage ?: detailError

                    binding.detailError.visibility =
                        if (errorMessage != null) View.VISIBLE else View.GONE

                    binding.detailError.text = errorMessage.orEmpty()

                    if (errorMessage != null) {
                        pendingActionMessage = null
                    }

                    if (
                        wasProcessing &&
                        !state.isProcessing &&
                        currentMovieId > 0
                    ) {
                        if (state.errorMessage == null && pendingActionMessage != null) {
                            sharedCollectionEventViewModel.showSnackbar(pendingActionMessage!!)
                            pendingActionMessage = null
                            findNavController().navigateUp()
                        } else if (state.errorMessage != null) {
                            pendingActionMessage = null
                        }
                        refreshCollectionStatus(currentMovieId)
                    }

                    wasProcessing = state.isProcessing
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
