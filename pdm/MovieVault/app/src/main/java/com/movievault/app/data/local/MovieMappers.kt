package com.movievault.app.data.local

import com.movievault.app.data.remote.MovieDto
import com.movievault.app.domain.model.Movie

fun MovieDto.toEntity() = MovieEntity(
    id = id,
    title = title,
    director = director,
    genre = genre,
    releaseYear = releaseYear,
    rating = rating,
    description = description,
    posterUrl = posterUrl,
    watched = watched,
    createdAt = createdAt,
    userId = userId,
)

fun MovieEntity.toDomain() = Movie(
    id = id,
    title = title,
    director = director,
    genre = genre,
    releaseYear = releaseYear,
    rating = rating,
    description = description,
    posterUrl = posterUrl,
    watched = watched,
    createdAt = createdAt,
    userId = userId,
)

fun Movie.toEntity() = MovieEntity(
    id = id,
    title = title,
    director = director,
    genre = genre,
    releaseYear = releaseYear,
    rating = rating,
    description = description,
    posterUrl = posterUrl,
    watched = watched,
    createdAt = createdAt,
    userId = userId,
)
