package com.metronome.toolshell

data class ClientTool(
    val code: String,
    val name: String,
    val icon: String,
    val description: String,
    val sort: Int,
    val version: String,
    val packageHash: String,
    val fileSize: Long
)

data class LatestPackage(
    val code: String,
    val hash: String,
    val version: String,
    val fileSize: Long,
    val minShellVersion: String
)
