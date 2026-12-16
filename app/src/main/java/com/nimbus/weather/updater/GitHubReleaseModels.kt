package com.nimbus.weather.updater

import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
    val tag_name: String,
    val name: String = "",
    val body: String = "",
    val html_url: String = "",
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    val name: String,
    val browser_download_url: String,
    val size: Long = 0L,
)

@Serializable
data class GitHubCommitItem(
    val sha: String = "",
    val commit: GitHubCommitDetails = GitHubCommitDetails(),
)

@Serializable
data class GitHubCommitDetails(
    val message: String = "",
)
