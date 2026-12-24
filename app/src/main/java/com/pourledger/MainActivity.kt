package com.pourledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pourledger.data.AppDb
import com.pourledger.data.newId
import com.pourledger.ui.*

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                val nav = rememberNavController()
                val db = remember { AppDb.get(this) }
                val beans = remember { db.beans() }
                val brews = remember { db.brews() }
                val setup = remember { db.setup() }
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route
                val tabs = listOf("brews" to "Brews", "beans" to "Beans", "setup" to "Setup")

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (tabs.any { it.first == route }) NavigationBar {
                            tabs.forEach { (target, label) ->
                                NavigationBarItem(
                                    selected = route == target,
                                    onClick = {
                                        nav.navigate(target) {
                                            popUpTo("beans")
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = {},
                                    label = { Text(label) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    NavHost(nav, startDestination = "beans", modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
                        composable("beans") {
                            BeanListScreen(beans, onOpen = { nav.navigate("bean/$it") }, onAdd = { nav.navigate("bean/${newId()}") })
                        }
                        composable("bean/{id}") {
                            BeanScreen(beans, it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
                        }
                        composable("brews") {
                            BrewListScreen(brews, onOpen = { nav.navigate("brew/$it") }, onAdd = { nav.navigate("brew/${newId()}") })
                        }
                        composable("brew/{id}") {
                            BrewScreen(brews, setup, it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
                        }
                        composable("setup") {
                            SetupScreen(setup, onStructure = { nav.navigate("structure/$it") })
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
