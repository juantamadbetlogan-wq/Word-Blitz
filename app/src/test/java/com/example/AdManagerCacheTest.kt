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

    @Test
    fun cleansBrokenVariationsSeedAndPreservesStampedSeed() {
        val cacheDir = tempFolder.newFolder("cache_seed")
        val dataDir = tempFolder.newFolder("data_seed")
        val appWebView = File(dataDir, "app_webview").apply { mkdirs() }

        val seed = File(appWebView, "variations_seed")
        val newSeed = File(appWebView, "variations_seed_new")
        val stamp = File(appWebView, "variations_stamp")

        // Seed without a valid stamp or empty staging seed should be cleaned
        seed.writeBytes(byteArrayOf(1, 2, 3))
        newSeed.writeBytes(byteArrayOf())
        AdManager.repairWebViewCacheIfCorrupted(cacheDir, dataDir)
        assertFalse(seed.exists())
        assertFalse(newSeed.exists())

        // Seed with a valid non-empty stamp should be preserved
        seed.writeBytes(byteArrayOf(1, 2, 3, 4))
        stamp.writeText("123456")
        AdManager.repairWebViewCacheIfCorrupted(cacheDir, dataDir)
        assertTrue(seed.exists())
        assertTrue(stamp.exists())
    }
}
