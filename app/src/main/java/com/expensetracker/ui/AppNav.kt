package com.expensetracker.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.expensetracker.ui.addexpense.AddExpenseScreen
import com.expensetracker.ui.chat.ChatScreen
import com.expensetracker.ui.detail.ExpenseDetailScreen
import com.expensetracker.ui.home.HomeScreen
import com.expensetracker.ui.scan.ScanScreen
import com.expensetracker.ui.settings.ApiKeyScreen

@Composable
fun AppNav() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onAddExpense = { navController.navigate("add") },
                onScanBill = { navController.navigate("scan") },
                onOpenChat = { navController.navigate("chat") },
                onOpenApiKey = { navController.navigate("apikey") },
                onExpenseClick = { id -> navController.navigate("expense/$id") },
            )
        }
        composable("chat") {
            ChatScreen(onBack = { navController.popBackStack() })
        }
        composable("apikey") {
            ApiKeyScreen(onBack = { navController.popBackStack() })
        }
        composable("add") {
            AddExpenseScreen(onDone = { navController.popBackStack() })
        }
        composable(
            "edit/{expenseId}",
            arguments = listOf(navArgument("expenseId") { type = NavType.LongType }),
        ) { entry ->
            AddExpenseScreen(
                expenseId = entry.arguments?.getLong("expenseId") ?: 0L,
                onDone = { navController.popBackStack() },
            )
        }
        composable("scan") {
            ScanScreen(onDone = { navController.popBackStack() })
        }
        composable(
            "expense/{expenseId}",
            arguments = listOf(navArgument("expenseId") { type = NavType.LongType }),
        ) { entry ->
            ExpenseDetailScreen(
                expenseId = entry.arguments?.getLong("expenseId") ?: 0L,
                onEdit = { id -> navController.navigate("edit/$id") },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
