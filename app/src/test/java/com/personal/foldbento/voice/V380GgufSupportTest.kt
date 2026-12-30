package com.personal.foldbento.voice

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class V380GgufSupportTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun validateModelFile_acceptsGgufExtension() {
        val gguf = tempFolder.newFile("EXAONE-4.0-1.2B-Q4_K_M.gguf")
        gguf.writeBytes(ByteArray(1024 * 1024 + 64))
        val res = LocalModelStorage.validateModelFile(gguf.absolutePath)
        assertTrue(res.isValid)
        assertEquals("EXAONE-4.0-1.2B-Q4_K_M.gguf", res.fileName)
        assertTrue(LocalModelStorage.isGgufPath(gguf.absolutePath))
        assertEquals("llama.cpp (GGUF)", LocalModelStorage.engineLabelForPath(gguf.absolutePath))
    }

    @Test
    fun validateModelFile_acceptsTaskAndRejectsUnsupported() {
        val task = tempFolder.newFile("gemma-3n-E2B-it-int4.task")
        task.writeBytes(ByteArray(1024 * 1024 + 64))
        assertTrue(LocalModelStorage.validateModelFile(task.absolutePath).isValid)
        assertFalse(LocalModelStorage.isGgufPath(task.absolutePath))
        assertEquals("MediaPipe (LiteRT)", LocalModelStorage.engineLabelForPath(task.absolutePath))

        val bad = File(tempFolder.root, "notes.txt").apply { writeBytes(ByteArray(1024 * 1024 + 64)) }
        assertFalse(LocalModelStorage.validateModelFile(bad.absolutePath).isValid)
    }

    @Test
    fun unifiedLocalLlmRunner_routesAndUnloadsInactiveEngine() {
        val events = mutableListOf<String>()
        val fakeMediaPipe = object : LocalLlmRunner {
            override fun ensureLoaded(modelPath: String): Result<Unit> {
                events.add("mp:load:$modelPath")
                return Result.success(Unit)
            }
            override fun generateResponse(prompt: String): Result<String> {
                events.add("mp:gen:$prompt")
                return Result.success("MP_REPLY")
            }
            override fun unload() {
                events.add("mp:unload")
            }
        }
        val fakeGguf = object : LocalLlmRunner {
            override fun ensureLoaded(modelPath: String): Result<Unit> {
                events.add("gguf:load:$modelPath")
                return Result.success(Unit)
            }
            override fun generateResponse(prompt: String): Result<String> {
                events.add("gguf:gen:$prompt")
                return Result.success("GGUF_REPLY")
            }
            override fun unload() {
                events.add("gguf:unload")
            }
        }

        val unified = UnifiedLocalLlmRunner(fakeMediaPipe, fakeGguf)

        // 1. Load .task -> MediaPipe
        assertTrue(unified.ensureLoaded("/models/gemma.task").isSuccess)
        assertEquals("MP_REPLY", unified.generateResponse("안녕").getOrNull())

        // 2. Switch to .gguf -> unloads MediaPipe, loads GGUF
        assertTrue(unified.ensureLoaded("/models/EXAONE-4.0-1.2B-Q4_K_M.gguf").isSuccess)
        assertEquals("GGUF_REPLY", unified.generateResponse("반가워").getOrNull())

        assertTrue(events.contains("mp:unload"))
        assertTrue(events.contains("gguf:load:/models/EXAONE-4.0-1.2B-Q4_K_M.gguf"))
        assertTrue(events.contains("gguf:gen:반가워"))

        unified.unload()
        assertEquals("gguf:unload", events.last())
    }

    @Test
    fun stripThinkingBlocks_removesReasoningTags() {
        val raw = "<think>사용자가 인사를 했다. 반갑게 대답하자.</think>\n안녕하세요! 오늘 어떤 도움이 필요하신가요?"
        assertEquals("안녕하세요! 오늘 어떤 도움이 필요하신가요?", stripThinkingBlocks(raw))
    }
}
