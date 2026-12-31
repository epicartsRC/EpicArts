package com.epicarts.nas

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var tvFolderTitle: TextView
    private lateinit var tvEmptyState: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var listFiles: ListView
    private lateinit var bottomNavigation: BottomNavigationView

    private var currentDir: File = Environment.getExternalStorageDirectory()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvFolderTitle = findViewById(R.id.tvFolderTitle)
        tvEmptyState = findViewById(R.id.tvEmptyState)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        listFiles = findViewById(R.id.listFiles)
        bottomNavigation = findViewById(R.id.bottomNavigation)

        btnGrantPermission.setOnClickListener {
            requestAllFilesPermission()
        }

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_storage -> {
                    loadStorageView()
                    true
                }
                R.id.nav_settings -> {
                    tvFolderTitle.text = "Settings"
                    btnGrantPermission.visibility = View.VISIBLE
                    btnGrantPermission.text = "Manage Storage Permission"
                    listFiles.visibility = View.GONE
                    tvEmptyState.visibility = View.VISIBLE
                    tvEmptyState.text = "EpicArts v1.0\nTap above to open All files access settings."
                    true
                }
                else -> false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (bottomNavigation.selectedItemId == R.id.nav_storage) {
            loadStorageView()
        }
    }

    private fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            } catch (e: Exception) {
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                startActivity(intent)
            }
        }
    }

    private fun loadStorageView() {
        tvFolderTitle.text = currentDir.name.ifEmpty { "Internal Storage" }
        if (!hasStorageAccess()) {
            btnGrantPermission.visibility = View.VISIBLE
            btnGrantPermission.text = "Grant Storage Access"
            listFiles.visibility = View.GONE
            tvEmptyState.visibility = View.VISIBLE
            tvEmptyState.text = "Allow 'All files access' so EpicArts can display your files."
            return
        }

        btnGrantPermission.visibility = View.GONE
        val entries = currentDir.listFiles()
            ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            ?: emptyList()

        if (entries.isEmpty()) {
            listFiles.visibility = View.GONE
            tvEmptyState.visibility = View.VISIBLE
            tvEmptyState.text = "No files found in ${currentDir.absolutePath}"
        } else {
            tvEmptyState.visibility = View.GONE
            listFiles.visibility = View.VISIBLE
            val names = entries.map { if (it.isDirectory) "📁 ${it.name}" else "📄 ${it.name}" }
            listFiles.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
            listFiles.setOnItemClickListener { _, _, position, _ ->
                val clicked = entries[position]
                if (clicked.isDirectory) {
                    currentDir = clicked
                    loadStorageView()
                }
            }
        }
    }
}
