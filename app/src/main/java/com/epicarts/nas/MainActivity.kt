package com.epicarts.nas

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.epicarts.nas.data.LocalMediaScanner
import com.epicarts.nas.ui.EpicArtsDashboardScreen
import com.epicarts.nas.ui.StorageUiState
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var uiState by mutableStateOf(StorageUiState())

    private val legacyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshAll(forcePermissionPrompt = false)
    }

    private val manageStorageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshAll(forcePermissionPrompt = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshStorageStats()
        ensureStorageAccess()
        scanMedia()

        setContent {
            EpicArtsDashboardScreen(
                state = uiState,
                onOpenRecent = { item ->
                    Toast.makeText(this, "Opening ${item.name}", Toast.LENGTH_SHORT).show()
                },
                onOpenCategory = { categoryId ->
                    Toast.makeText(this, "Category: $categoryId", Toast.LENGTH_SHORT).show()
                },
                onOpenBin = {
                    Toast.makeText(this, "Bin (45d) — coming next", Toast.LENGTH_SHORT).show()
                },
                onOpenCompressed = {
                    Toast.makeText(this, "Compressed files — coming next", Toast.LENGTH_SHORT).show()
                },
                onOpenLocalStorage = {
                    ensureStorageAccess()
                    refreshAll(forcePermissionPrompt = false)
                },
                onRefresh = {
                    refreshAll(forcePermissionPrompt = true)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStorageStats()
        if (hasStoragePermission()) {
            scanMedia()
        }
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun ensureStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                manageStorageLauncher.launch(intent)
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    private fun refreshAll(forcePermissionPrompt: Boolean) {
        refreshStorageStats()
        if (forcePermissionPrompt && !hasStoragePermission()) {
            ensureStorageAccess()
        }
        scanMedia()
    }

    private fun refreshStorageStats() {
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        uiState = uiState.copy(
            usedBytes = (total - free).coerceAtLeast(0L),
            totalBytes = total.coerceAtLeast(1L)
        )
    }

    private fun scanMedia() {
        lifecycleScope.launch {
            uiState = uiState.copy(isRefreshing = true)
            uiState = LocalMediaScanner.scan(this@MainActivity, uiState)
        }
    }
}
