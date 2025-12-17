package com.example.associateconnect.DataClass

data class InstantAvailabilityConfig(
    val isChatEnabled: Boolean = false,
    val isAudioCallEnabled: Boolean = false,
    val isVideoCallEnabled: Boolean = false
)

data class ScheduledAvailabilityConfig(
    val isChatEnabled: Boolean = false,
    val isAudioCallEnabled: Boolean = false,
    val isVideoCallEnabled: Boolean = false,
    val isInPersonEnabled: Boolean = false,
    val isOfficeVisitEnabled: Boolean = false
)
