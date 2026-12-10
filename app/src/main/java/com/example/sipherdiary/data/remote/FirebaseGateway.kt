package com.example.sipherdiary.data.remote

import android.content.Context
import android.content.pm.ApplicationInfo
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Pintu masuk ke Firebase.
 *
 * Firebase aktif jika `app/google-services.json` dipasang (lihat README). Mode demo (login &
 * backup disimulasikan lokal) HANYA tersedia di build debug tanpa file itu. Lihat [BackendMode].
 */
class FirebaseGateway(context: Context) {

    private val firebaseReady: Boolean = runCatching {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    }.getOrDefault(false)

    val mode: BackendMode = BackendMode.resolve(
        // Gradle hanya membuat resource google_app_id jika google-services.json ada
        hasFirebaseConfig = context.resources.getIdentifier("google_app_id", "string", context.packageName) != 0,
        firebaseReady = firebaseReady,
        isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    )

    /** true hanya jika Firebase benar-benar siap dipakai. */
    val isConfigured: Boolean get() = mode == BackendMode.FIREBASE

    val auth: FirebaseAuth? get() = if (isConfigured) FirebaseAuth.getInstance() else null
    val firestore: FirebaseFirestore? get() = if (isConfigured) FirebaseFirestore.getInstance() else null
    val storage: FirebaseStorage? get() = if (isConfigured) FirebaseStorage.getInstance() else null

    val currentUid: String? get() = auth?.currentUser?.uid
}

/** Mengubah Task Google Play Services menjadi fungsi suspend (tanpa library tambahan). */
suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> cont.resumeWithException(error)
            task.isCanceled -> cont.cancel()
            else -> cont.resume(task.result)
        }
    }
}