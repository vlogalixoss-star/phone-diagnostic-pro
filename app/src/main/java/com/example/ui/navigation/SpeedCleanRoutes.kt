package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface SpeedCleanRoute {
    @Serializable
    data object Dashboard : SpeedCleanRoute

    @Serializable
    data object JunkCleaner : SpeedCleanRoute

    @Serializable
    data object VideoCleaner : SpeedCleanRoute

    @Serializable
    data object PhoneBooster : SpeedCleanRoute

    @Serializable
    data object SecurityScanner : SpeedCleanRoute

    @Serializable
    data object StorageAnalyzer : SpeedCleanRoute

    @Serializable
    data object FileManager : SpeedCleanRoute

    @Serializable
    data object Settings : SpeedCleanRoute

    @Serializable
    data object PrivacyPolicy : SpeedCleanRoute
}
