package com.example.foldermap

import java.io.File
import kotlin.system.exitProcess

// Runs in a Shizuku process with shell privileges. Returns folder names only.
class FolderService : IFolderService.Stub() {
    override fun listFolders(path: String): Array<String>? =
        File(path).listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            ?.sortedBy { it.lowercase() }
            ?.toTypedArray() // null means access was refused

    override fun destroy() { exitProcess(0) }
}
