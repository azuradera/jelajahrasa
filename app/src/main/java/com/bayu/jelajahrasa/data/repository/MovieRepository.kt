package com.bayu.jelajahrasa.data.repository

import androidx.room.withTransaction
import com.bayu.jelajahrasa.data.local.AppDatabase
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import com.bayu.jelajahrasa.data.mapper.toEntity
import com.bayu.jelajahrasa.data.remote.MovieRemoteDataSource
import com.bayu.jelajahrasa.data.remote.dto.MovieDetailDto
import com.bayu.jelajahrasa.model.MoviePageResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class MovieRepository(
    private val database: AppDatabase,
    private val remoteDataSource: MovieRemoteDataSource = MovieRemoteDataSource()
) {

    private val movieDao = database.movieDao()

    suspend fun discoverMovies(
        genreIds: String? = null,
        sortBy: String = "popularity.desc",
        year: Int? = null,
        minimumRating: Double? = null,
        maximumRating: Double? = null,
        originCountry: String? = null,
        page: Int = 1
    ): MoviePageResult {
        val response = remoteDataSource.getMovies(
            genreIds = genreIds,
            sortBy = sortBy,
            year = year,
            minimumRating = minimumRating,
            maximumRating = maximumRating,
            originCountry = originCountry,
            page = page
        )

        val movies = response.results.map { it.toEntity() }

        database.withTransaction {
            movieDao.insertMovies(movies)
        }

        return MoviePageResult(
            movies = movies,
            currentPage = response.page,
            totalPages = response.totalPages.coerceAtMost(500),
            totalResults = response.totalResults
        )
    }

    suspend fun searchMovies(
        query: String,
        page: Int = 1
    ): MoviePageResult {
        val response = remoteDataSource.searchMovies(
            query = query,
            page = page
        )

        val movies = response.results.map { it.toEntity() }

        database.withTransaction {
            movieDao.insertMovies(movies)
        }

        return MoviePageResult(
            movies = movies,
            currentPage = response.page,
            totalPages = response.totalPages.coerceAtMost(500),
            totalResults = response.totalResults
        )
    }

    suspend fun getMovieGenres() =
        remoteDataSource.getGenres()

    suspend fun getMovieDetails(movieId: Int): MovieDetailDto {
        val detail = remoteDataSource.getMovieDetails(movieId, "id-ID")
        if (detail.overview.isBlank()) {
            val englishDetail = remoteDataSource.getMovieDetails(movieId, "en-US")
            if (englishDetail.overview.isNotBlank()) {
                return englishDetail
            }
        }
        return detail
    }

    fun getAllMovies(): Flow<List<MovieEntity>> {
        return movieDao.getAllMovies()
    }

    suspend fun getMovieKeywords(movieId: Int): List<String> {
        val cachedMovie = movieDao.getMovieById(movieId)
        if (cachedMovie != null && cachedMovie.keywords.isNotBlank()) {
            return cachedMovie.keywords.split(",").filter { it.isNotBlank() }
        }

        val remoteKeywords = try {
            remoteDataSource.getKeywords(movieId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }

        val keywordsString = remoteKeywords.joinToString(",")
        if (keywordsString.isNotBlank() && cachedMovie != null) {
            movieDao.updateMovieKeywords(movieId, keywordsString)
        }

        return remoteKeywords
    }

    suspend fun getMovieById(movieId: Int): MovieEntity? {
        return movieDao.getMovieById(movieId)
    }
}
