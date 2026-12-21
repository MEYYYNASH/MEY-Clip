package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig

class SecurePrefsManager(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e(TAG, "Falling back to standard SharedPreferences due to Keystore error", e)
            appContext.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    fun getApiKey(): String {
        val saved = prefs.getString(KEY_GEMINI_API_KEY, "")?.trim().orEmpty()
        if (saved.isNotEmpty()) return saved
        val buildKey = runCatching {
            val field = BuildConfig::class.java.getDeclaredField("GEMINI_API_KEY")
            (field.get(null) as? String)?.trim().orEmpty()
        }.getOrDefault("")
        return if (buildKey == "MY_GEMINI_API_KEY") "" else buildKey
    }

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun getOutputTreeUri(): String? = prefs.getString(KEY_OUTPUT_TREE_URI, null)

    fun saveOutputTreeUri(uri: String?) {
        if (uri.isNullOrBlank()) {
            prefs.edit().remove(KEY_OUTPUT_TREE_URI).apply()
        } else {
            prefs.edit().putString(KEY_OUTPUT_TREE_URI, uri).apply()
        }
    }

    fun getOutputFolderLabel(): String =
        prefs.getString(KEY_OUTPUT_FOLDER_LABEL, "Movies/MEY_Studio (MediaStore)")
            ?: "Movies/MEY_Studio (MediaStore)"

    fun saveOutputFolderLabel(label: String) {
        prefs.edit().putString(KEY_OUTPUT_FOLDER_LABEL, label).apply()
    }

    fun getGithubRepo(): String =
        prefs.getString(KEY_GITHUB_REPO, DEFAULT_GITHUB_REPO)?.trim().orEmpty()
            .ifEmpty { DEFAULT_GITHUB_REPO }

    fun saveGithubRepo(repoSlug: String) {
        val cleaned = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        prefs.edit().putString(KEY_GITHUB_REPO, cleaned.ifEmpty { DEFAULT_GITHUB_REPO }).apply()
    }

    companion object {
        private const val TAG = "SecurePrefsManager"
        private const val PREFS_NAME = "mey_studio_secure_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_OUTPUT_TREE_URI = "output_tree_uri"
        private const val KEY_OUTPUT_FOLDER_LABEL = "output_folder_label"
        private const val KEY_GITHUB_REPO = "github_repo_slug"
        const val DEFAULT_GITHUB_REPO = "MEYYYNASH/MEY-Clip"
    }
}
