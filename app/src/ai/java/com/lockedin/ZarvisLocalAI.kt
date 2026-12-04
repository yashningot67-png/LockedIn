package com.lockedin

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File

// AI variant: on-device model through Google LiteRT-LM. Everything that touches the library lives ONLY in this file.
object ZarvisLocalAI {
    private val main = Handler(Looper.getMainLooper())
    private var engine: Engine? = null
    private var conv: Conversation? = null
    @Volatile private var busy = false
    private val lock = Any()

    fun supported() = true
    fun modelFile(c: Context) = File(c.filesDir, "zarvis_model.litertlm")
    fun hasModel(c: Context): Boolean { val f = modelFile(c); return f.exists() && f.length() > 1_000_000L }
    fun ready() = engine != null

    @Synchronized
    private fun ensure(c: Context): Engine {
        engine?.let { return it }
        val cfg = EngineConfig(
            modelPath = modelFile(c).absolutePath,
            backend = Backend.CPU(),
            maxNumTokens = 3072,
            cacheDir = c.cacheDir.absolutePath
        )
        val e = Engine(cfg)
        e.initialize()
        engine = e
        return e
    }

    // history: list of (isUser, text). Callbacks always arrive on the main thread.
    fun ask(
        c: Context, system: String, history: List<Pair<Boolean, String>>, user: String,
        onChunk: (String) -> Unit, onDone: () -> Unit, onError: (String) -> Unit
    ) {
        val app = c.applicationContext
        Thread {
            val t0 = System.currentTimeMillis(); var got = false
            while (!got) {
                synchronized(lock) { if (!busy) { busy = true; got = true } }
                if (!got) {
                    if (System.currentTimeMillis() - t0 > 150000L) { main.post { onError("busy") }; return@Thread }
                    try { Thread.sleep(300) } catch (x: InterruptedException) {}
                }
            }
            try {
                val e = ensure(app)
                conv?.let { try { it.close() } catch (x: Throwable) {} }
                conv = null
                // chat templates need strictly alternating roles that start with the user
                val h = ArrayList<Pair<Boolean, String>>()
                for (m in history) { if (h.isEmpty() && !m.first) continue; if (h.isNotEmpty() && h.last().first == m.first) h[h.size - 1] = m else h.add(m) }
                var userText = user
                if (h.isNotEmpty() && h.last().first) { userText = h.last().second + "\n" + user; h.removeAt(h.size - 1) }
                var tail = h.takeLast(6)
                while (tail.isNotEmpty() && !tail.first().first) tail = tail.drop(1)
                val msgs = tail.map { if (it.first) Message.user(it.second) else Message.model(it.second) }
                val cc = ConversationConfig(
                    systemInstruction = Contents.of(system),
                    initialMessages = msgs,
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
                )
                val cv = e.createConversation(cc)
                conv = cv
                cv.sendMessageAsync(userText, object : MessageCallback {
                    override fun onMessage(message: Message) { val s = message.toString(); main.post { onChunk(s) } }
                    override fun onDone() { busy = false; main.post { onDone() } }
                    override fun onError(throwable: Throwable) { busy = false; val m = throwable.message ?: "error"; main.post { onError(m) } }
                })
            } catch (t: Throwable) {
                busy = false
                val m = t.message ?: t.javaClass.simpleName
                main.post { onError(m) }
            }
        }.start()
    }

    fun cancel() { try { conv?.cancelProcess() } catch (t: Throwable) {} }

    @Synchronized
    fun release() {
        try { conv?.close() } catch (t: Throwable) {}
        conv = null
        try { engine?.close() } catch (t: Throwable) {}
        engine = null
        busy = false
    }
}
