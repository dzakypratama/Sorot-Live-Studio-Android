package com.sorot.studio.core.common

sealed interface AppResult<out T, out E> {
    data class Success<out T>(val data: T) : AppResult<T, Nothing>
    data class Failure<out E>(val error: E) : AppResult<Nothing, E>

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): E? = (this as? Failure)?.error
}

inline fun <T, E, R> AppResult<T, E>.map(transform: (T) -> R): AppResult<R, E> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}

inline fun <T, E, R> AppResult<T, E>.flatMap(transform: (T) -> AppResult<R, E>): AppResult<R, E> = when (this) {
    is AppResult.Success -> transform(data)
    is AppResult.Failure -> this
}

inline fun <T, E> AppResult<T, E>.onSuccess(action: (T) -> Unit): AppResult<T, E> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T, E> AppResult<T, E>.onFailure(action: (E) -> Unit): AppResult<T, E> {
    if (this is AppResult.Failure) action(error)
    return this
}
