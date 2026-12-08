package com.example.foldermap;

interface IFolderService {
    String[] listFolders(String path) = 1;
    void destroy() = 16777114;
}
