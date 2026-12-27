package com.jarvis.assistant.wake

import android.content.Context
import android.content.res.AssetManager
import org.vosk.Model
import java.io.File
import java.io.FileOutputStream

/**
 * Recursively unpacks assets/model-en-us to filesDir/model-en-us once using an .unpacked_v1 marker,
 * then loads the offline Vosk Model.
 */
object VoskModelLoader {
    private const val ASSET_DIR = "model-en-us"
    private const val MARKER_FILE = ".unpacked_v1"

    fun loadModel(context: Context): Model? {
        return try {
            val destDir = File(context.filesDir, ASSET_DIR)
            val marker = File(destDir, MARKER_FILE)
            if (!marker.exists()) {
                if (destDir.exists()) destDir.deleteRecursively()
                destDir.mkdirs()
                copyAssetDir(context.assets, ASSET_DIR, destDir)
                marker.createNewFile()
            }
            Model(destDir.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    private fun copyAssetDir(assets: AssetManager, assetPath: String, destDir: File) {
        val entries = assets.list(assetPath) ?: return
        if (entries.isEmpty()) {
            assets.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output ->
                    input.copyTo(output)
                }
            }
            return
        }
        if (!destDir.exists()) destDir.mkdirs()
        for (entry in entries) {
            val subAsset = "$assetPath/$entry"
            val subDest = File(destDir, entry)
            val subEntries = assets.list(subAsset)
            if (subEntries.isNullOrEmpty()) {
                assets.open(subAsset).use { input ->
                    FileOutputStream(subDest).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                copyAssetDir(assets, subAsset, subDest)
            }
        }
    }
}
