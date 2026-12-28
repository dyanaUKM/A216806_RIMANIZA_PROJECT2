package com.example.a216806_rimaniza_project2.data

// Google (GPS & Firebase) bagi result dalam bentuk Task + callback.
// Function ni tukar Task jadi suspend function, supaya boleh guna dalam coroutine
// macam biasa: val result = task.awaitResult()

import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
