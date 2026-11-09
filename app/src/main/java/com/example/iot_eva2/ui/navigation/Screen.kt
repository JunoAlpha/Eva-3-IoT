package com.example.iot_eva2.ui.navigation

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Register : Screen("register")
    object Recovery : Screen("recovery")
    object Dashboard : Screen("dashboard")
    object Profile : Screen("profile")
}
