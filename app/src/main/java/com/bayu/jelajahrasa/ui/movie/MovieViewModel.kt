package com.bayu.jelajahrasa.ui.movie

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bayu.jelajahrasa.ThemePreferences
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import com.bayu.jelajahrasa.data.remote.dto.GenreDto
import com.bayu.jelajahrasa.data.repository.CollectionRepository
import com.bayu.jelajahrasa.data.repository.MovieRepository
import com.bayu.jelajahrasa.model.Mood
import com.bayu.jelajahrasa.model.MovieFilter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class MovieUiState(
    val movies: List<MovieEntity> = emptyList(),
    val genres: List<GenreDto> = emptyList(),
    val selectedMood: Mood? = null,
    val recommendationMode: String = ThemePreferences.MODE_ACCURATE,
    val activeFilter: MovieFilter = MovieFilter(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isLoadingGenres: Boolean = false,
    val errorMessage: String? = null,
    val genreErrorMessage: String? = null,
    val searchQuery: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0
)

class MovieViewModel(
    private val repository: MovieRepository,
    private val collectionRepository: CollectionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieUiState())
    val uiState = _uiState.asStateFlow()

    private var requestJob: Job? = null
    private var genreJob: Job? = null
    private val shownMovieIds = mutableSetOf<Int>()
    private var currentMoodPage = 1

    fun setRecommendationMode(mode: String) {
        if (_uiState.value.recommendationMode != mode) {
            _uiState.value = _uiState.value.copy(recommendationMode = mode)
            val mood = _uiState.value.selectedMood
            if (mood != null) {
                recommendByMood(mood, isNewSession = true)
            }
        }
    }

    fun recommendByMood(mood: Mood, isNewSession: Boolean = true) {
        requestJob?.cancel()

        if (isNewSession) {
            shownMovieIds.clear()
            currentMoodPage = (1..3).random()
        }

        if (_uiState.value.recommendationMode == ThemePreferences.MODE_FAST) {
            recommendFastByMood(mood, isNewSession)
        } else {
            recommendAccurateByMood(mood, isNewSession)
        }
    }

    private fun recommendFastByMood(mood: Mood, isNewSession: Boolean = true) {
        val filter = MovieFilter(
            genreIds = mood.getGenreIds(),
            sortBy = "popularity.desc",
            minimumRating = 5.0
        )

        val currentList = if (isNewSession) emptyList() else _uiState.value.movies

        _uiState.value = _uiState.value.copy(
            selectedMood = mood,
            searchQuery = "",
            activeFilter = filter,
            movies = currentList,
            isLoading = isNewSession,
            isLoadingMore = !isNewSession,
            errorMessage = null
        )

        requestJob = viewModelScope.launch {
            try {
                val page = currentMoodPage
                val result = repository.discoverMovies(
                    genreIds = filter.genreIds,
                    sortBy = filter.sortBy,
                    year = filter.year,
                    minimumRating = filter.minimumRating,
                    page = page
                )

                val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                val watchedMovieIds = if (userId != null) {
                    collectionRepository.getWatchedMovieIds(userId)
                } else {
                    emptyList()
                }

                val validCandidates = result.movies.filter { movie ->
                    !watchedMovieIds.contains(movie.movieId) &&
                    !shownMovieIds.contains(movie.movieId)
                }.shuffled()

                var selectedMovies = validCandidates.take(10)

                if (selectedMovies.size < 10) {
                    val fallbackCandidates = result.movies.filter { movie ->
                        !watchedMovieIds.contains(movie.movieId)
                    }.shuffled()
                    selectedMovies = fallbackCandidates.take(10)
                }

                currentMoodPage += 1
                if (currentMoodPage > 5) currentMoodPage = 1

                shownMovieIds.addAll(selectedMovies.map { it.movieId })

                _uiState.value = _uiState.value.copy(
                    movies = selectedMovies,
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = 1,
                    totalPages = 1,
                    totalResults = selectedMovies.size
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = exception.localizedMessage
                        ?: "Gagal mengambil rekomendasi suasana hati."
                )
            }
        }
    }

    private fun recommendAccurateByMood(mood: Mood, isNewSession: Boolean = true) {
        val sortOptionsList = listOf("vote_average.desc", "popularity.desc", "vote_count.desc")
        val randomSort = sortOptionsList.random()

        val filter = MovieFilter(
            genreIds = mood.getGenreIds(),
            sortBy = randomSort,
            minimumRating = 5.0
        )

        val currentList = if (isNewSession) emptyList() else _uiState.value.movies

        _uiState.value = _uiState.value.copy(
            selectedMood = mood,
            searchQuery = "",
            activeFilter = filter,
            movies = currentList,
            isLoading = isNewSession,
            isLoadingMore = !isNewSession,
            errorMessage = null
        )

        requestJob = viewModelScope.launch {
            val startTime = SystemClock.elapsedRealtime()

            try {
                val p1 = currentMoodPage
                val p2 = currentMoodPage + 1
                val p3 = currentMoodPage + 2

                val (page1, page2, page3) = coroutineScope {
                    val d1 = async { repository.discoverMovies(genreIds = filter.genreIds, sortBy = filter.sortBy, year = filter.year, minimumRating = filter.minimumRating, page = p1) }
                    val d2 = async { repository.discoverMovies(genreIds = filter.genreIds, sortBy = filter.sortBy, year = filter.year, minimumRating = filter.minimumRating, page = p2) }
                    val d3 = async { repository.discoverMovies(genreIds = filter.genreIds, sortBy = filter.sortBy, year = filter.year, minimumRating = filter.minimumRating, page = p3) }
                    Triple(d1.await(), d2.await(), d3.await())
                }

                val discoverEndTime = SystemClock.elapsedRealtime()
                val discoverDuration = discoverEndTime - startTime

                val allCandidates = (page1.movies + page2.movies + page3.movies).distinctBy { it.movieId }

                val keywordsStartTime = SystemClock.elapsedRealtime()
                val semaphore = Semaphore(10)

                val cacheHitCounter = AtomicInteger(0)
                val networkFetchCounter = AtomicInteger(0)
                val successCounter = AtomicInteger(0)
                val failureCounter = AtomicInteger(0)
                val http429Counter = AtomicInteger(0)

                val activeConcurrency = AtomicInteger(0)
                val maxConcurrency = AtomicInteger(0)
                val requestDurations = ConcurrentHashMap<Int, Long>()

                val newKeywordsToCache = ConcurrentHashMap<Int, String>()

                val scoredMovies = coroutineScope {
                    allCandidates.map { movie ->
                        async {
                            semaphore.withPermit {
                                val currentActive = activeConcurrency.incrementAndGet()
                                var max = maxConcurrency.get()
                                while (currentActive > max) {
                                    if (maxConcurrency.compareAndSet(max, currentActive)) break
                                    max = maxConcurrency.get()
                                }

                                val reqStart = SystemClock.elapsedRealtime()
                                val kwResult = repository.getMovieKeywordsResult(movie.movieId)
                                val reqDuration = SystemClock.elapsedRealtime() - reqStart
                                requestDurations[movie.movieId] = reqDuration

                                activeConcurrency.decrementAndGet()

                                if (kwResult.isCacheHit) {
                                    cacheHitCounter.incrementAndGet()
                                    successCounter.incrementAndGet()
                                } else {
                                    networkFetchCounter.incrementAndGet()
                                    if (kwResult.isSuccess) {
                                        successCounter.incrementAndGet()
                                        if (kwResult.keywords.isNotEmpty()) {
                                            newKeywordsToCache[movie.movieId] = kwResult.keywords.joinToString(",")
                                        }
                                    } else {
                                        failureCounter.incrementAndGet()
                                        if (kwResult.isHttp429) {
                                            http429Counter.incrementAndGet()
                                        }
                                    }
                                }

                                val score = mood.calculateScore(movie, kwResult.keywords)
                                movie to score
                            }
                        }
                    }.awaitAll()
                }

                val keywordsEndTime = SystemClock.elapsedRealtime()
                val keywordsDuration = keywordsEndTime - keywordsStartTime

                val roomSaveStartTime = SystemClock.elapsedRealtime()
                if (newKeywordsToCache.isNotEmpty()) {
                    repository.saveBatchKeywords(newKeywordsToCache)
                }
                val roomSaveDuration = SystemClock.elapsedRealtime() - roomSaveStartTime

                val scoringStartTime = SystemClock.elapsedRealtime()

                val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                val watchedMovieIds = if (userId != null) {
                    collectionRepository.getWatchedMovieIds(userId)
                } else {
                    emptyList()
                }

                val validCandidates = scoredMovies.filter { (movie, score) ->
                    !watchedMovieIds.contains(movie.movieId) &&
                    !shownMovieIds.contains(movie.movieId) &&
                    score >= 4.0
                }.sortedByDescending { it.second }

                var selectedMovies = validCandidates.map { it.first }.take(10)

                if (selectedMovies.size < 10) {
                    val fallbackCandidates = scoredMovies.filter { (movie, _) ->
                        !watchedMovieIds.contains(movie.movieId)
                    }.sortedByDescending { it.second }

                    selectedMovies = fallbackCandidates.map { it.first }.take(10)
                }

                val scoringEndTime = SystemClock.elapsedRealtime()
                val scoringDuration = scoringEndTime - scoringStartTime
                val totalTime = SystemClock.elapsedRealtime() - startTime

                val sortedDurations = requestDurations.values.sorted()
                val minDur = sortedDurations.firstOrNull() ?: 0L
                val maxDur = sortedDurations.lastOrNull() ?: 0L
                val avgDur = if (sortedDurations.isNotEmpty()) sortedDurations.average() else 0.0
                val medianDur = if (sortedDurations.isNotEmpty()) sortedDurations[sortedDurations.size / 2] else 0L
                val p90Dur = if (sortedDurations.isNotEmpty()) sortedDurations[(sortedDurations.size * 0.9).toInt().coerceAtMost(sortedDurations.size - 1)] else 0L
                val gt1s = sortedDurations.count { it > 1000 }
                val gt2s = sortedDurations.count { it > 2000 }

                Log.d("MoodAccuratePerf", "=== Mode Akurat Performance Report ===")
                Log.d("MoodAccuratePerf", "Discover Duration   : ${discoverDuration}ms")
                Log.d("MoodAccuratePerf", "Keywords Duration   : ${keywordsDuration}ms (Candidates: ${allCandidates.size})")
                Log.d("MoodAccuratePerf", "Max Concurrency Seen: ${maxConcurrency.get()}")
                Log.d("MoodAccuratePerf", "Request Durations   : Min=${minDur}ms, Max=${maxDur}ms, Avg=${String.format("%.1f", avgDur)}ms, Median=${medianDur}ms, P90=${p90Dur}ms")
                Log.d("MoodAccuratePerf", "Long Requests       : >1s: $gt1s, >2s: $gt2s")
                Log.d("MoodAccuratePerf", "Cache Hits          : ${cacheHitCounter.get()}")
                Log.d("MoodAccuratePerf", "Network Fetches     : ${networkFetchCounter.get()}")
                Log.d("MoodAccuratePerf", "Successful Requests : ${successCounter.get()}")
                Log.d("MoodAccuratePerf", "Failed Requests     : ${failureCounter.get()}")
                Log.d("MoodAccuratePerf", "HTTP 429 Errors     : ${http429Counter.get()}")
                Log.d("MoodAccuratePerf", "Room Batch Save     : ${roomSaveDuration}ms (${newKeywordsToCache.size} updated)")
                Log.d("MoodAccuratePerf", "Scoring Duration    : ${scoringDuration}ms")
                Log.d("MoodAccuratePerf", "TOTAL PROCESS TIME  : ${totalTime}ms")

                currentMoodPage += 3
                if (currentMoodPage > 10) currentMoodPage = 1

                shownMovieIds.addAll(selectedMovies.map { it.movieId })

                _uiState.value = _uiState.value.copy(
                    movies = selectedMovies,
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = 1,
                    totalPages = 1,
                    totalResults = selectedMovies.size
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = exception.localizedMessage
                        ?: "Gagal mengambil rekomendasi suasana hati."
                )
            }
        }
    }

    fun loadMoreMoodRecommendations() {
        val mood = _uiState.value.selectedMood ?: return
        if (_uiState.value.isLoading || _uiState.value.isLoadingMore) return
        recommendByMood(mood, isNewSession = true)
    }

    fun applyFilters(filter: MovieFilter) {
        _uiState.value = _uiState.value.copy(
            selectedMood = null,
            searchQuery = "",
            activeFilter = filter
        )

        loadMovies(filter)
    }

    fun clearFilters() {
        val filter = MovieFilter()

        _uiState.value = _uiState.value.copy(
            selectedMood = null,
            searchQuery = "",
            activeFilter = filter
        )

        loadMovies(filter)
    }

    private fun loadMovies(
        filter: MovieFilter,
        page: Int = 1,
        append: Boolean = false
    ) {
        requestJob?.cancel()

        _uiState.value = _uiState.value.copy(
            movies = if (append) _uiState.value.movies else emptyList(),
            isLoading = !append,
            isLoadingMore = append,
            errorMessage = null
        )

        requestJob = viewModelScope.launch {

            try {
                val result = repository.discoverMovies(
                    genreIds = filter.genreIds,
                    sortBy = filter.sortBy,
                    year = filter.year,
                    minimumRating = filter.minimumRating,
                    maximumRating = filter.maximumRating,
                    originCountry = filter.originCountry,
                    page = page
                )

                val currentMovies = _uiState.value.movies

                _uiState.value = _uiState.value.copy(
                    movies = if (append) {
                        (currentMovies + result.movies).distinctBy { it.movieId }
                    } else {
                        result.movies
                    },
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = result.currentPage,
                    totalPages = result.totalPages,
                    totalResults = result.totalResults
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = exception.localizedMessage
                        ?: "Gagal memuat film."
                )
            }
        }
    }

    fun searchMovies(query: String, page: Int = 1, append: Boolean = false) {
        requestJob?.cancel()

        _uiState.value = _uiState.value.copy(
            selectedMood = null,
            searchQuery = query,
            movies = if (append) _uiState.value.movies else emptyList(),
            isLoading = !append,
            isLoadingMore = append,
            errorMessage = null
        )

        requestJob = viewModelScope.launch {
            try {
                val result = repository.searchMovies(query, page)
                val currentMovies = _uiState.value.movies

                _uiState.value = _uiState.value.copy(
                    movies = if (append) {
                        (currentMovies + result.movies).distinctBy { it.movieId }
                    } else {
                        result.movies
                    },
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = result.currentPage,
                    totalPages = result.totalPages,
                    totalResults = result.totalResults
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = exception.localizedMessage
                        ?: "Gagal mencari film."
                )
            }
        }
    }

    fun loadNextPage() {
        val currentState = _uiState.value
        if (currentState.isLoading || currentState.isLoadingMore || currentState.selectedMood != null || currentState.currentPage >= currentState.totalPages) {
            return
        }

        val nextPage = currentState.currentPage + 1
        if (currentState.searchQuery.isNotBlank()) {
            searchMovies(currentState.searchQuery, nextPage, append = true)
        } else {
            loadMovies(currentState.activeFilter, nextPage, append = true)
        }
    }

    fun loadGenres() {
        if (_uiState.value.genres.isNotEmpty() || _uiState.value.isLoadingGenres) return

        genreJob?.cancel()
        genreJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingGenres = true, genreErrorMessage = null)
            try {
                val response = repository.getMovieGenres()
                _uiState.value = _uiState.value.copy(
                    genres = response.genres,
                    isLoadingGenres = false
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingGenres = false,
                    genreErrorMessage = exception.localizedMessage ?: "Gagal memuat genre."
                )
            }
        }
    }
}
