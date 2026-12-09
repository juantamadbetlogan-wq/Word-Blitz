package com.example

import com.example.util.AdManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AdManagerCacheTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun repairsCorruptedWebViewCodeCacheAndPreservesHealthyCache() {
        val cacheDir = tempFolder.newFolder("cache")
        val codeCache = File(cacheDir, "WebView/Default/HTTP Cache/Code Cache")
        val brokenJs = File(codeCache, "js")
        brokenJs.mkdirs()

        // Broken js directory without index / index-dir should be wiped
        AdManager.repairWebViewCacheIfCorrupted(cacheDir)
        assertFalse(codeCache.exists())
        assertTrue(File(cacheDir, "WebView/Default/HTTP Cache").isDirectory)

        // Healthy js + wasm directories with index should be preserved
        val healthyJs = File(codeCache, "js")
        val healthyWasm = File(codeCache, "wasm")
        healthyJs.mkdirs()
        healthyWasm.mkdirs()
        File(healthyJs, "index").writeText("ok")
        File(healthyWasm, "index").writeText("ok")

        AdManager.repairWebViewCacheIfCorrupted(cacheDir)
        assertTrue(File(healthyJs, "index").exists())
        assertTrue(File(healthyWasm, "index").exists())
    }
}
