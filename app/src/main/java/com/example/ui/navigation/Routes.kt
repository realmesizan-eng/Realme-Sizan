package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Onboarding : AppRoute
    @Serializable data object Dashboard : AppRoute
    @Serializable data object Training : AppRoute
    @Serializable data object ChatLog : AppRoute
    @Serializable data object OrdersLeads : AppRoute
    @Serializable data object Analytics : AppRoute
    @Serializable data object Settings : AppRoute
}
