package com.example.foldermap

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rikka.shizuku.Shizuku

private const val ROOT = "/storage/emulated/0"

class MainActivity : ComponentActivity() {
    private var service by mutableStateOf<IFolderService?>(null)
    private var status by mutableStateOf("Start Shizuku, then tap Connect.")
    private val open = mutableStateMapOf<String, List<String>?>()

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, FolderService::class.java.name))
            .daemon(false).processNameSuffix("folders").version(1)
    }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = IFolderService.Stub.asInterface(binder)
            toggle(ROOT)
        }
        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            open.clear()
            status = "Connection lost. Check Shizuku, then tap Connect."
        }
    }
    private val permission = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) connect()
        else status = "Permission denied. Allow Folder Map inside Shizuku."
    }

    private fun connect() {
        if (!Shizuku.pingBinder()) { status = "Shizuku isn't running. Start it and try again."; return }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1); return
        }
        status = "Connecting…"
        Shizuku.bindUserService(args, connection)
    }

    private fun toggle(path: String) {
        if (path in open) { open.remove(path); return }
        try {
            open[path] = service?.listFolders(path)?.toList()
        } catch (e: Exception) {
            status = "Couldn’t read that folder: ${e.message}"
        }
    }

    // Flattens the expanded part of the tree into (path, depth) rows.
    private fun rows(path: String, depth: Int, out: MutableList<Pair<String, Int>>) {
        out.add(path to depth)
        open[path]?.forEach { rows("$path/$it", depth + 1, out) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permission)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(12.dp)) {
                        if (service == null) {
                            Text(status)
                            Button(onClick = { connect() }) { Text("Connect") }
                        } else {
                            val list = mutableListOf<Pair<String, Int>>()
                            rows(ROOT, 0, list)
                            LazyColumn {
                                items(list, key = { it.first }) { (path, depth) ->
                                    val children = open[path]
                                    val mark = when {
                                        path !in open -> "▸"
                                        children == null -> "🔒"
                                        children.isEmpty() -> "·"
                                        else -> "▾"
                                    }
                                    val name = if (path == ROOT) "Internal storage" else path.substringAfterLast('/')
                                    Text(
                                        "$mark  $name",
                                        Modifier.fillMaxWidth().clickable { toggle(path) }
                                            .padding(start = (depth * 16).dp, top = 12.dp, bottom = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permission)
        if (service != null) Shizuku.unbindUserService(args, connection, true)
        super.onDestroy()
    }
}
