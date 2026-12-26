package com.pourledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pourledger.data.AppDb
import com.pourledger.data.newId
import com.pourledger.ui.*

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PourTheme {
                val nav = rememberNavController()
                val db = remember { AppDb.get(this) }
                val beans = remember { db.beans() }
                val brews = remember { db.brews() }
                val setup = remember { db.setup() }
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route
                val tabs = listOf(
                    Triple("home", "Home", Icons.Filled.Home),
                    Triple("brews", "Brews", Icons.AutoMirrored.Filled.List),
                    Triple("beans", "Beans", Icons.Filled.Star),
                    Triple("gear", "Gear", Icons.Filled.Build),
                    Triple("setup", "Setup", Icons.Filled.Settings),
                )

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (tabs.any { it.first == route }) NavigationBar {
                            tabs.forEach { (target, label, image) ->
                                NavigationBarItem(
                                    selected = route == target,
                                    onClick = {
                                        nav.navigate(target) {
                                            popUpTo("home")
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(image, contentDescription = null) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
                        composable("home") {
                            HomeScreen(
                                beans, brews,
                                onNewBrew = { nav.navigate("brew/${newId()}") },
                                onRepeat = { nav.navigate("brew/${newId()}?from=$it") },
                                onNewBean = { nav.navigate("bean/${newId()}") },
                                onOpenBrew = { nav.navigate("brew/$it") },
                            )
                        }
                        composable("beans") {
                            BeanListScreen(beans, onOpen = { nav.navigate("bean/$it") }, onAdd = { nav.navigate("bean/${newId()}") })
                        }
                        composable("bean/{id}") {
                            BeanScreen(beans, it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
                        }
                        composable("brews") {
                            BrewListScreen(brews, onOpen = { nav.navigate("brew/$it") }, onAdd = { nav.navigate("brew/${newId()}") })
                        }
                        composable(
                            "brew/{id}?from={from}",
                            arguments = listOf(navArgument("from") { nullable = true; defaultValue = null }),
                        ) {
                            BrewScreen(brews, setup, it.arguments!!.getString("id")!!, it.arguments?.getString("from"), onBack = { nav.popBackStack() })
                        }
                        composable("gear") {
                            GearScreen(setup, onStructure = { nav.navigate("structure/$it") })
                        }
                        composable("setup") {
                            SetupScreen()
                        }
                        composable("structure/{id}") {
                            StructureScreen(setup, it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
