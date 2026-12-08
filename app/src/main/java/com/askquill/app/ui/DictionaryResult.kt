package com.askquill.app.ui

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun <T> dictionaryResult(
    requestKey: Any?,
    debounceMillis: Long = 0,
    load: () -> T
): Result<T>? = key(requestKey) {
    val result by produceState<Result<T>?>(initialValue = null) {
        if (debounceMillis > 0) delay(debounceMillis)
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(load())
            } catch (error: IOException) {
                Result.failure(error)
            } catch (error: SQLiteException) {
                Result.failure(error)
            }
        }
    }
    result
}
