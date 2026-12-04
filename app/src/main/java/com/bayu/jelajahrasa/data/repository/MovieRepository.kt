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

data class KeywordResult(
    val keywords: List<String>,
    val isCacheHit: Boolean,
    val isSuccess: Boolean,
    val isHttp429: Boolean = false
)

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

    suspend fun getMovieKeywordsResult(movieId: Int): KeywordResult {
        val cachedMovie = movieDao.getMovieById(movieId)
        if (cachedMovie != null && cachedMovie.keywords.isNotBlank()) {
            val keywordsList = cachedMovie.keywords.split(",").filter { it.isNotBlank() }
            return KeywordResult(
                keywords = keywordsList,
                isCacheHit = true,
                isSuccess = true
            )
        }

        var isHttp429Error = false
        val remoteKeywords = try {
            remoteDataSource.getKeywords(movieId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (e.message?.contains("429") == true || (e is retrofit2.HttpException && e.code() == 429)) {
                isHttp429Error = true
            }
            emptyList()
        }

        val isSuccess = remoteKeywords.isNotEmpty() || !isHttp429Error

        return KeywordResult(
            keywords = remoteKeywords,
            isCacheHit = false,
            isSuccess = isSuccess,
            isHttp429 = isHttp429Error
        )
    }

    suspend fun getMovieKeywords(movieId: Int): List<String> {
        return getMovieKeywordsResult(movieId).keywords
    }

    suspend fun saveBatchKeywords(keywordsMap: Map<Int, String>) {
        if (keywordsMap.isNotEmpty()) {
            movieDao.updateBatchMovieKeywords(keywordsMap)
        }
    }

    suspend fun getMovieById(movieId: Int): MovieEntity? {
        return movieDao.getMovieById(movieId)
    }
}
