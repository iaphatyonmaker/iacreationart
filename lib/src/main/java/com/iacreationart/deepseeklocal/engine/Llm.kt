package com.iacreationart.deepseeklocal.engine

object Llm {

    init {
        System.loadLibrary("llama-android")
    }

    fun interface TokenCallback {
        fun onToken(token: String)
    }

    external fun loadModel(modelPath: String, nCtx: Int, nThreads: Int): Long

    external fun sendPrompt(handle: Long, prompt: String, callback: TokenCallback): Boolean

    external fun stopGeneration(handle: Long)

    external fun freeModel(handle: Long)
}
