package com.lockedin

import android.content.Context
import java.io.File

// NO-AI variant: same API, no external library. ZARVIS runs in basic (template) mode.
object ZarvisLocalAI {
    fun supported() = false
    fun modelFile(c: Context) = File(c.filesDir, "zarvis_model.litertlm")
    fun hasModel(c: Context) = false
    fun ready() = false
    fun ask(
        c: Context, system: String, history: List<Pair<Boolean, String>>, user: String,
        onChunk: (String) -> Unit, onDone: () -> Unit, onError: (String) -> Unit
    ) { onError("no_ai") }
    fun cancel() {}
    fun release() {}
}
