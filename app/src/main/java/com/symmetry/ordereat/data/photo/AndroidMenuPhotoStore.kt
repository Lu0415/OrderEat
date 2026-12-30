package com.symmetry.ordereat.data.photo

import android.content.Context
import android.net.Uri
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class AndroidMenuPhotoStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val compressor: ImageCompressor,
) : MenuPhotoStore {

    override suspend fun save(imageUri: String, fileName: String): String {
        val target = File(context.filesDir, "menu_photos/$fileName")
        try {
            compressor.compress(Uri.parse(imageUri), target)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        return target.absolutePath
    }

    override suspend fun readBase64(path: String): String? = withContext(Dispatchers.IO) {
        File(path).takeIf { it.exists() }?.let { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }
    }

    override suspend fun delete(path: String) {
        withContext(Dispatchers.IO) { File(path).delete() }
    }
}
